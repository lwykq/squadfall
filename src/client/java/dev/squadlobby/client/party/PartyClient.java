package dev.squadlobby.client.party;

import dev.squadlobby.client.ui.Notify;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.squadlobby.client.LobbyConfig;
import dev.squadlobby.client.SquadLobbyClient;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.PlayerSkin;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Squads with zero setup. Every Squadfall game connects to a free public message relay (see {@link Relay})
 * and squadmates sync through it directly: who's in the squad, ready state, the leader's mode, lobby skins
 * and the shared drop-in countdown. Nobody hosts anything.
 *
 * Squad traffic is encrypted with a key made from the squad code: everyone who has the code can read it. Inbox
 * and status messages use a key made from the player's public Minecraft id, so that only hides them from casual
 * onlookers: treat private messages and status as readable by others, and treat everything received as untrusted
 * (see {@link #clean}).
 */
public final class PartyClient {
	private PartyClient() {}

	public static final int MAX_SIZE = 8;
	private static final long ONLINE_MS = 8_000;      // a squadmate is "online" if heard within this
	private static final long GONE_MS = 20_000;       // ...and removed from the squad after this
	private static final long COUNTDOWN_MS = 4_000;
	private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no 0/O, 1/I

	public record Member(UUID uuid, String name, boolean ready, boolean online, String emote, long emoteStart, boolean inGame) {}
	public record Invite(String partyId, String from) {}
	public record Party(String id, UUID leader, String code, int maxSize, String modeIp, String modeName, int launchSeq,
	                    long launchIn, String launchIp, String launchName, List<Member> members, boolean allLead, boolean open) {}
	public record State(UUID you, Party party, List<Invite> invites) {
		public boolean inSquad() { return party != null && party.members().size() > 1; }
		public boolean isLeader() { return party == null || party.leader().equals(you); }
		/** Leader, or everyone when the leader turned on "everyone can lead". */
		public boolean canLead() { return isLeader() || party.allLead(); }
		public List<Member> others() {
			List<Member> out = new ArrayList<>();
			if (party != null) for (Member m : party.members()) if (!m.uuid().equals(you)) out.add(m);
			return out;
		}
		public boolean othersReady() {
			for (Member m : others()) if (!m.ready()) return false;
			return true;
		}
		public boolean allReady() {
			if (party == null) return false;
			for (Member m : party.members()) if (!m.ready()) return false;
			return true;
		}
		public int readyCount() {
			int n = 0;
			if (party != null) for (Member m : party.members()) if (m.ready()) n++;
			return n;
		}
		public boolean meReady() {
			if (party != null) for (Member m : party.members()) if (m.uuid().equals(you)) return m.ready();
			return false;
		}
	}

	public enum Status { CONNECTING, ONLINE, OFFLINE, BANNED }

	/** Called when the shared countdown hits zero: everyone joins the server together. */
	public interface LaunchListener { void onLaunch(String ip, String name); }

	// ------------------------------------------------------------------ squad state (guarded by LOCK)

	private static final class Mate {
		final UUID uuid; String name = "?"; boolean ready; long heard; long joined, offset; String emote = ""; long emoteStart; boolean inGame; String server = ""; int level = 1; String pad = "theme", tag = "white"; boolean afk, admin;
		Mate(UUID uuid) { this.uuid = uuid; }
	}

	private static final Object LOCK = new Object();
	private static final Map<UUID, Mate> mates = new LinkedHashMap<>();
	private static final Map<String, Long> invitesIn = new LinkedHashMap<>();   // code -> received at
	private static final Map<String, String> inviteFrom = new ConcurrentHashMap<>();
	private static String code = "", topic = "";
	private static byte[] key;
	private static UUID leader;
	private static long cfgVersion;
	private static int maxSize = 4;
	private static String modeIp = "", modeName = "";
	private static final Map<UUID, Long> kicked = new java.util.HashMap<>();   // uuid -> when (a kick lasts 10 minutes, or until you invite them back)
	private static final long KICK_MS = 600_000;
	private static boolean meReady;
	private static volatile String myEmote = "";
	private static volatile long myEmoteStart;
	private static long joinedAt;
	private static int launchSeq;
	private static boolean leaderCountdown;
	private static boolean allLead, pendingCancel, publicSquad;
	private static String lastLocalSel;

	/** One line in squad chat. system = join/leave/ready notices. */
	public record ChatLine(String name, String text, long time, boolean system, UUID from) {}
	private static final java.util.Deque<ChatLine> chat = new java.util.concurrent.ConcurrentLinkedDeque<>();
	private static final Map<String, Long> joinRequests = new ConcurrentHashMap<>();       // name -> when
	private static final Map<UUID, String> presenceInfo = new ConcurrentHashMap<>();       // uuid -> "In lobby" etc
	private static volatile long lastSkinShare;

	private static volatile State state = new State(null, null, List.of());
	private static volatile Status status = Status.CONNECTING;
	private static volatile String message = "";
	private static volatile long messageTime;
	private static volatile long dropDeadline;
	private static volatile String dropIp = "", dropName = "";
	private static volatile LaunchListener launchListener;

	private static Relays relay;
	private static ScheduledExecutorService exec;
	private static UUID me;
	private static String myName = "";
	private static String homeCode;
	private static final SecureRandom RNG = new SecureRandom();
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).build();

	// skins and presence
	private static final Map<UUID, PlayerSkin> skins = new ConcurrentHashMap<>();
	private static final Map<UUID, Integer> skinHashes = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> presence = new ConcurrentHashMap<>();
	private static final Map<String, UUID> knownUuids = new ConcurrentHashMap<>();   // lowercase name -> uuid
	private static volatile byte[] mySkinPng;
	private static volatile boolean mySkinSlim;

	// ------------------------------------------------------------------ lifecycle

	private static final long startedAt = System.currentTimeMillis();

	public static void start(LaunchListener listener) {
		launchListener = listener;
		if (exec != null) return;
		dev.squadlobby.client.TickHooks.register(PartyClient::tickDrop);
		dev.squadlobby.client.TickHooks.register(PartyClient::tickHost);
		exec = Executors.newSingleThreadScheduledExecutor(r -> {
			Thread t = new Thread(r, "Squadfall-Squad");
			t.setDaemon(true);
			return t;
		});
		exec.scheduleWithFixedDelay(PartyClient::loop, 2000, 500, TimeUnit.MILLISECONDS);
	}

	private static long lastConnectTry, lastBeat, lastPresence, lastPing;

	private static void loop() {
		try {
			if (me == null) {
				Minecraft mc = Minecraft.getInstance();
				if (mc == null || mc.getUser() == null) return;
				me = mc.getUser().getProfileId();
				myName = mc.getUser().getName();
				knownUuids.put(myName.toLowerCase(Locale.ROOT), me);
				loadKnownUuids();
				homeCode = LobbyConfig.get("myCode", "");
				if (homeCode.length() != 6) { homeCode = newCode(); LobbyConfig.set("myCode", homeCode); }
			}
			long now = System.currentTimeMillis();
			if (relay == null) {
				relay = new Relays(PartyClient::onRelayMessage, PartyClient::onRelayConnected);
				Runtime.getRuntime().addShutdownHook(new Thread(PartyClient::goodbye, "Squadfall-Goodbye"));
			}
			if (!relay.maintain()) { // (connects in the background: two relays, so one being down doesn't split the squad)
				if (lastConnectTry == 0) lastConnectTry = now;
				status = now - lastConnectTry < 20_000 ? Status.CONNECTING : Status.OFFLINE;
				if (status == Status.OFFLINE && now - lastOfflineLog > 30_000) { lastOfflineLog = now; SquadLobbyClient.LOGGER.info("Squad relays unreachable, retrying ({})", relay.lastError); }
				return;
			}
			if (Admins.banned(me)) { // banned by the owner: squads, friends and messages are off
				if (status != Status.BANNED) leaveEverything();
				status = Status.BANNED;
				return;
			}
			if (status != Status.ONLINE) SquadLobbyClient.LOGGER.info("Squads connected via {}", relay.broker());
			status = Status.ONLINE;
			if (republish) { // a relay (re)connected: make sure it has everything others need to see us
				republish = false;
				if (!code.isEmpty()) {
					publishMe();
					publishSkin();
					boolean lead;
					synchronized (LOCK) { lead = me.equals(leader); }
					if (lead) publishCfg();
				}
				presenceDirty = true;
			}
			if (code.isEmpty()) enterSquad(homeCode, true);
			if (now - lastBeat > 2000) { lastBeat = now; publishMe(); }
			if (now - lastSkinShare > 5000) { // keep the squad showing your current skin (Locker or your real one)
				lastSkinShare = now;
				var cur = dev.squadlobby.client.skins.SkinLibrary.currentForSquad();
				if (cur != null && (mySkinPng == null || !java.util.Arrays.equals(cur.png(), mySkinPng) || cur.slim() != mySkinSlim)) shareSkin(cur.png(), cur.slim());
			}
			if (now - lastPresence > 12_000 || presenceDirty) { lastPresence = now; presenceDirty = false; publishPresence(); }
			if (now - lastWatch > 20_000) { lastWatch = now; watchFriends(); }
			if (now - lastPing > 10_000) { lastPing = now; relay.ping(); }
			tickSquad(now);
		} catch (Throwable t) {
			SquadLobbyClient.LOGGER.debug("squad loop error", t);
		}
	}

	private static volatile boolean republish;
	private static long lastOfflineLog;

	private static void onRelayConnected() {
		relay.subscribe(inboxTopic(me));
		relay.subscribe(inboxTopic(me) + "/#"); // mailboxes: private messages friends sent while you were away
		relay.subscribe(Admins.STATE_TOPIC); // who's an admin / banned (signed by the owner)
		watched.clear();
		synchronized (LOCK) { if (!code.isEmpty()) subscribeSquad(); }
		republish = true;
	}

	/** Banned: leave the squad and look offline to everyone. */
	private static void leaveEverything() {
		synchronized (LOCK) {
			if (!code.isEmpty()) {
				relay.publish(topic + "/m/" + h(me.toString()), new byte[0], true);
				relay.unsubscribe(topic + "/#");
			}
			code = "";
			topic = "";
			mates.clear();
		}
		JsonObject off = new JsonObject();
		off.addProperty("ts", System.currentTimeMillis());
		off.addProperty("off", true);
		relay.publish(presenceTopic(me), seal(userKey(me), off), true);
		rebuildState();
	}

	/** The game is closing: squadmates see you leave right away, and friends see you go offline. */
	private static void goodbye() {
		try {
			if (relay == null || me == null || !relay.connected()) return;
			String t;
			synchronized (LOCK) { t = topic; }
			if (!t.isEmpty()) {
				relay.publishNow(t + "/m/" + h(me.toString()), new byte[0], true);
			}
			JsonObject off = new JsonObject();
			off.addProperty("ts", System.currentTimeMillis());
			off.addProperty("off", true);
			relay.publishNow(presenceTopic(me), seal(userKey(me), off), true);
			Thread.sleep(300);
		} catch (Throwable ignored) {
		}
	}

	// ------------------------------------------------------------------ public API (used by the screens)

	public static State state() { return state; }
	public static Status status() { return status; }

	public static String message() {
		return System.currentTimeMillis() - messageTime < 5000 ? message : "";
	}

	public static void say(String msg) {
		message = msg;
		messageTime = System.currentTimeMillis();
	}

	public static void joinCode(String c) {
		String clean = c.trim().toUpperCase(Locale.ROOT).replace("-", "").replace(" ", "");
		if (clean.length() != 6) { say("Squad codes are 6 letters/numbers"); return; }
		run(() -> {
			if (clean.equals(code)) { say("You're already in that squad"); return; }
			enterSquad(clean, clean.equals(homeCode));
			say("Joining squad " + clean + "...");
		});
	}

	public static void accept(String partyCode) {
		synchronized (LOCK) { invitesIn.remove(partyCode); }
		joinCode(partyCode);
	}

	/** The multiplayer server you're on right now ("" in the lobby; your home-network address while hosting a world). */
	public static String currentServer() {
		Minecraft mc = Minecraft.getInstance();
		try {
			if (mc.level == null) return "";
			if (mc.isLocalServer()) return lanAddress;
			var d = mc.getCurrentServer();
			if (d == null) return "";
			return d.ip == null ? "" : d.ip;
		} catch (RuntimeException e) {
			return "";
		}
	}

	// ------------------------------------------------------------------ worlds: ready up for a singleplayer world

	private static volatile String lanAddress = "";
	private static volatile boolean hostPending;
	private static int hostWait;
	private static volatile long awaitHostUntil;
	private static volatile String awaitHostName = "";

	public static boolean isWorldMode(String ip) { return ip != null && ip.startsWith("world:"); }

	/** You're opening the squad's world: once it has loaded, it's opened to your home network for the squad. */
	public static void hostWorld() {
		hostPending = true;
		lanAddress = "";
	}

	/** A squadmate is opening the world: join it as soon as they're in. */
	public static void awaitHost(String worldName) {
		awaitHostUntil = System.currentTimeMillis() + 90_000;
		awaitHostName = worldName;
		say("Your leader is opening " + worldName + "... you'll join in a moment");
	}

	public static boolean waitingForHost() { return System.currentTimeMillis() < awaitHostUntil; }

	private static void tickHost(Minecraft mc) {
		if (mc.level == null && !lanAddress.isEmpty()) lanAddress = "";
		hostWait = mc.level != null && mc.player != null && mc.getSingleplayerServer() != null ? hostWait + 1 : 0;
		if (hostPending && hostWait > 40) { // (counts client ticks: works even if the game is paused)
			hostPending = false;
			boolean squad;
			synchronized (LOCK) { squad = !mates.isEmpty(); }
			if (!squad) return;
			try {
				var server = mc.getSingleplayerServer();
				int port = server.isPublished() ? server.getPort() : net.minecraft.util.HttpUtil.getAvailablePort();
				if (!server.isPublished()) server.publishServer(net.minecraft.server.MinecraftServer.MultiplayerScope.LAN, port);
				lanAddress = localAddress() + ":" + port;
				presenceDirty = true;
				InGame.note("World opened for your squad at " + lanAddress + " (works for squadmates on the same Wi-Fi/network)");
				run(PartyClient::publishMe);
			} catch (Exception e) {
				SquadLobbyClient.LOGGER.warn("Could not open world to the squad", e);
			}
		}
		if (waitingForHost() && mc.level == null) {
			String target = "";
			synchronized (LOCK) {
				Mate l = leader == null ? null : mates.get(leader);
				if (l != null && l.inGame && l.server != null && !l.server.isEmpty()) target = l.server;
			}
			if (!target.isEmpty()) {
				awaitHostUntil = 0;
				dev.squadlobby.client.modes.ServerModes.connectTo(mc.gui.screen(), target, awaitHostName);
			}
		}
	}

	/** This computer's address on the home network (what squadmates on the same Wi-Fi connect to). */
	private static String localAddress() {
		try {
			for (var ni : java.util.Collections.list(java.net.NetworkInterface.getNetworkInterfaces())) {
				if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
				String n = ni.getDisplayName().toLowerCase(Locale.ROOT);
				if (n.contains("virtual") || n.contains("vmware") || n.contains("hyper-v") || n.contains("vpn")) continue;
				for (var a : java.util.Collections.list(ni.getInetAddresses()))
					if (a instanceof java.net.Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress();
			}
			return java.net.InetAddress.getLocalHost().getHostAddress();
		} catch (Exception e) {
			return "127.0.0.1";
		}
	}

	/** The server a squadmate is playing on right now ("" if they're in the lobby or singleplayer). */
	public static String serverOf(UUID uuid) {
		synchronized (LOCK) {
			Mate m = mates.get(uuid);
			return m == null || !m.inGame || m.server == null ? "" : m.server;
		}
	}

	public static void decline(String partyCode) {
		synchronized (LOCK) { invitesIn.remove(partyCode); }
		rebuildState();
	}

	public static void leave() {
		run(() -> { enterSquad(homeCode, true); say("You left the squad"); });
	}

	/** You blocked someone: if they're in the squad you lead, they're removed. */
	static void onBlocked(String name) {
		UUID target = null;
		synchronized (LOCK) {
			for (Mate m : mates.values()) if (m.name.equalsIgnoreCase(name)) target = m.uuid;
		}
		if (target != null) kick(target);
	}

	public static void kick(UUID uuid) {
		run(() -> {
			synchronized (LOCK) {
				if (!me.equals(leader)) { say("Only the leader can kick"); return; }
				kicked.put(uuid, System.currentTimeMillis());
				mates.remove(uuid);
			}
			publishCfg();
			rebuildState();
		});
	}

	public static void setReady(boolean ready) {
		if (ready) { dev.squadlobby.client.Progression.event("ready", 1); dev.squadlobby.client.Sfx.ready(); }
		run(() -> {
			synchronized (LOCK) { meReady = ready; }
			publishMe();
			rebuildState();
		});
	}

	public static void setSize(int size) {
		int wanted = Math.max(1, Math.min(MAX_SIZE, size));
		LobbyConfig.set("squadSize", Integer.toString(wanted));
		run(() -> {
			synchronized (LOCK) {
				if (!me.equals(leader) && !allLead) { say("Only the leader can change squad size"); return; }
				maxSize = Math.max(wanted, mates.size() + 1); // everyone already in the squad keeps their spot
			}
			publishCfg();
			rebuildState();
		});
	}

	/** Leader: hand the crown to a squadmate. */
	public static void promote(UUID uuid) {
		run(() -> {
			String name;
			synchronized (LOCK) {
				if (!me.equals(leader)) { say("Only the leader can do that"); return; }
				Mate m = mates.get(uuid);
				if (m == null) return;
				name = m.name;
				leader = uuid;
				leaderCountdown = false;
			}
			publishCfg();
			system(name + " is the squad leader now");
			sendChat(name + " is the squad leader now", true);
			rebuildState();
		});
	}

	/** Leader: a public squad's friends can join with one click (no invite or request needed). */
	public static void setPublic(boolean on) {
		LobbyConfig.set("squadPublic", on ? "1" : "0");
		run(() -> {
			synchronized (LOCK) {
				if (!me.equals(leader)) { say("Only the leader can do that"); return; }
				publicSquad = on;
			}
			publishCfg();
			presenceDirty = true;
			sendChat(on ? "The squad is public: friends can join without an invite" : "The squad is private: invite only", true);
			say(on ? "Public squad: friends can join you with one click" : "Private squad: invite only");
			rebuildState();
		});
	}

	/** Leader: let everyone in the squad pick the mode and size. */
	public static void setAllLead(boolean on) {
		run(() -> {
			synchronized (LOCK) {
				if (!me.equals(leader)) { say("Only the leader can do that"); return; }
				allLead = on;
			}
			publishCfg();
			sendChat(on ? "Everyone can pick the mode now" : "Only the leader picks the mode now", true);
			rebuildState();
		});
	}

	// ---- chat ----

	public static List<ChatLine> chatLines() { return new ArrayList<>(chat); }

	/** Newest chat message from this player in the last few seconds (for speech bubbles), or null. */
	public static ChatLine recentChatFrom(UUID u, long withinMs) {
		long now = System.currentTimeMillis();
		ChatLine best = null;
		for (ChatLine c : chat) {
			boolean dm = c.name().endsWith("(to you)") || c.name().startsWith("You to"); // private: never a public bubble
			if (!c.system() && !dm && u.equals(c.from()) && now - c.time() < withinMs) best = c;
		}
		return best;
	}

	// ---- squad extras: level, styles, AFK, reactions ----

	/** What a squadmate is showing off: their level, glow pad and name tag style, and whether they're AFK. */
	public record Extra(int level, String pad, String tag, boolean afk, boolean admin) {}
	private static volatile boolean afk;
	private static final Map<UUID, ChatLine> reactions = new ConcurrentHashMap<>();

	public static Extra extraOf(UUID uuid) {
		if (uuid != null && uuid.equals(me)) return new Extra(dev.squadlobby.client.Progression.level(), dev.squadlobby.client.Progression.padId(), dev.squadlobby.client.Progression.tagId(), afk, dev.squadlobby.client.Admin.broadcast());
		synchronized (LOCK) {
			Mate m = mates.get(uuid);
			return m == null ? new Extra(1, "theme", "white", false, false) : new Extra(m.level, m.pad, m.tag, m.afk, m.admin);
		}
	}

	public static void setAfk(boolean away) {
		if (afk == away) return;
		afk = away;
		run(PartyClient::publishMe);
	}

	/** Quick reaction ("GG", "LET'S GO!") that floats up over your head on everyone's screen. */
	public static void react(String text) {
		reactions.put(me, new ChatLine(myName, text, System.currentTimeMillis(), false, me));
		dev.squadlobby.client.Progression.event("react", 1);
		dev.squadlobby.client.Sfx.react();
		run(() -> {
			JsonObject j = new JsonObject();
			byte[] k; String t;
			synchronized (LOCK) { if (code.isEmpty() || mates.isEmpty()) return; k = key; t = topic; }
			j.addProperty("uuid", me.toString());
			j.addProperty("text", text.length() > 16 ? text.substring(0, 16) : text);
			relay.publish(t + "/react", seal(k, j), false);
		});
	}

	private static void onReact(JsonObject j) {
		UUID u = UUID.fromString(j.get("uuid").getAsString());
		if (u.equals(me)) return;
		String text = j.get("text").getAsString();
		if (Social.muted(nameOf(u))) return;
		reactions.put(u, new ChatLine("", text.length() > 16 ? text.substring(0, 16) : text, System.currentTimeMillis(), false, u));
		dev.squadlobby.client.Sfx.react();
	}

	/** Their latest reaction, if it was in the last 2.5 seconds. */
	public static ChatLine reactionOf(UUID uuid) {
		ChatLine c = uuid == null ? null : reactions.get(uuid);
		return c != null && System.currentTimeMillis() - c.time() < 2500 ? c : null;
	}

	public static void chat(String text) {
		dev.squadlobby.client.Progression.event("message", 1);
		String t = text.strip();
		if (t.isEmpty()) return;
		if (t.length() > 120) t = t.substring(0, 120);
		String msg = t;
		addChat(new ChatLine(myName, msg, System.currentTimeMillis(), false, me));
		run(() -> sendChat(msg, false));
	}

	private static void sendChat(String text, boolean system) {
		sendChat(text, system, false);
	}

	private static void sendChat(String text, boolean system, boolean admin) {
		JsonObject j = new JsonObject();
		byte[] k; String t;
		synchronized (LOCK) {
			if (code.isEmpty() || mates.isEmpty()) return;
			k = key; t = topic;
		}
		j.addProperty("uuid", me.toString());
		j.addProperty("name", myName);
		j.addProperty("text", text);
		j.addProperty("sys", system);
		if (admin) {
			j.addProperty("adm", true);
			JsonObject env = Admins.signAnnouncement(text);
			if (env != null) j.add("env", env); // without a real admin signature it shows as a normal chat line
		}
		relay.publish(t + "/chat", seal(k, j), false);
	}

	/** Admin: an announcement your whole squad gets as a pop-up. */
	public static void announce(String text) {
		if (!dev.squadlobby.client.Admin.isMe()) return;
		String t = text.strip();
		if (t.length() > 100) t = t.substring(0, 100);
		String msg = t;
		system("[ADMIN] " + myName + ": " + msg);
		run(() -> sendChat(msg, true, true));
	}

	private static void onChat(JsonObject j) {
		UUID u = UUID.fromString(j.get("uuid").getAsString());
		if (u.equals(me) || Admins.banned(u)) return;
		synchronized (LOCK) { if (kicked.containsKey(u)) return; }
		String text = j.get("text").getAsString();
		if (text.length() > 120) text = text.substring(0, 120);
		String from = j.get("name").getAsString();
		if (j.has("adm") && j.get("adm").getAsBoolean() && dev.squadlobby.client.Admin.isAdmin(from, u) && Admins.isAnnouncement(j, text)) {
			addChat(new ChatLine("", "[ADMIN] " + from + ": " + text, System.currentTimeMillis(), true, u));
			Notify.push(Notify.Kind.ADMIN, "Announcement from " + from, text, u, from, "");
			return;
		}
		if (Social.muted(from)) return;
		addChat(new ChatLine(from, text, System.currentTimeMillis(), j.has("sys") && j.get("sys").getAsBoolean(), u));
	}

	private static String nameOf(UUID u) {
		synchronized (LOCK) { Mate m = mates.get(u); return m == null ? "" : m.name; }
	}

	/** A grey info line in your own chat (not sent to anyone). */
	public static void note(String text) {
		system(text);
	}

	private static void system(String text) {
		addChat(new ChatLine("", text, System.currentTimeMillis(), true, null));
	}

	/** Send a private message to a friend (works while they are in a game, and even while they're offline). */
	public static void dm(String name, String text) {
		Dms.send(name, text);
	}

	// ---- private conversations (stored and delivered by Dms) ----

	public static List<String> conversationPartners() { return Dms.partners(); }
	public static int unread(String name) { return Dms.unread(name); }
	public static int totalUnread() { return Dms.totalUnread(); }
	public static void markRead(String name) { Dms.markRead(name); }

	// helpers for Dms
	static void runAsync(Runnable r) { run(r); }
	static int RNG_INT() { return RNG.nextInt() & 0x7FFFFFFF; }
	static String myName() { return myName; }
	static UUID myId() { return me; }
	static UUID lookup(String name) { return uuidFor(name); }

	/** Finds the player's id (from memory, or the web on a side thread), then runs `then` on the squad thread. */
	static void lookupThen(String name, Consumer<UUID> then) {
		UUID known = knownUuids.get(name.toLowerCase(Locale.ROOT));
		if (known != null && trusted(name.toLowerCase(Locale.ROOT))) { run(() -> then.accept(known)); return; }
		LOOKUPS.execute(() -> {
			UUID u = uuidFor(name);
			run(() -> then.accept(u));
		});
	}
	static void toInbox(UUID target, JsonObject j) { relay.publish(inboxTopic(target), seal(userKey(target), j), false); }
	/** To someone's inbox, or a sub-topic of it (retained = waits for them if they're offline). */
	static void toInboxTopic(UUID target, String suffix, JsonObject j, boolean retain) { relay.publish(inboxTopic(target) + suffix, seal(userKey(target), j), retain); }
	static void publishRaw(String t, byte[] payload, boolean retain) { if (relay != null) relay.publish(t, payload, retain); }
	static void toMailbox(UUID target, JsonObject j) { relay.publish(inboxTopic(target) + "/m/" + h(me.toString()), seal(userKey(target), j), true); }
	static void showDm(String label, String text, UUID from) { addChat(new ChatLine(label, text, System.currentTimeMillis(), false, from)); }

	/** People in your squad right now (for /sfsquad). */
	public static List<String> squadNames() {
		List<String> out = new ArrayList<>();
		State s = state;
		if (s.party() != null) for (Member m : s.party().members()) out.add(m.name() + (m.uuid().equals(s.party().leader()) ? " (leader)" : ""));
		return out;
	}

	private static void addChat(ChatLine line) {
		if (Notify.chatLines()) InGame.chatLine(line);
		boolean dm = line.name().endsWith("(to you)") || line.name().startsWith("You to");
		if (!line.system() && !dm && line.from() != null && !line.from().equals(me) && Notify.inGame() && Social.inGameSquadChat())
			Notify.toast(Notify.Kind.SQUAD, "Squad chat", line.name() + ": " + line.text(), line.from(), "squadchat");
		chat.addLast(line);
		while (chat.size() > 300) chat.pollFirst();
		chatVersion++;
	}

	private static volatile int chatVersion;
	public static int chatVersion() { return chatVersion; }

	// ---- gifts ----

	/**
	 * Sends a shop item to someone as a gift. It waits on the relay until they're online, so offline friends
	 * get it next time they play. done gets true once it's sent (false if the name wasn't found).
	 */
	public static void sendGift(String name, String kind, String id, Consumer<Boolean> done) {
		lookupThen(name, target -> {
			if (target == null || target.equals(me)) { Minecraft.getInstance().execute(() -> done.accept(false)); return; }
			String gid = Long.toHexString(RNG.nextLong() & Long.MAX_VALUE);
			JsonObject j = new JsonObject();
			j.addProperty("type", "gift");
			j.addProperty("from", myName);
			j.addProperty("uuid", me.toString());
			j.addProperty("kind", kind);
			j.addProperty("id", id);
			j.addProperty("gid", gid);
			relay.publish(inboxTopic(target) + "/g/" + gid, seal(userKey(target), j), true);
			Minecraft.getInstance().execute(() -> done.accept(true));
		});
	}

	private static void onGift(JsonObject j) {
		String gid = j.has("gid") ? j.get("gid").getAsString() : "";
		String from = j.get("from").getAsString();
		String seen = LobbyConfig.get("giftsSeen", "");
		if (gid.isEmpty() || ("," + seen + ",").contains("," + gid + ",")) return;
		String keep = seen.isEmpty() ? gid : seen + "," + gid;
		if (keep.length() > 1200) keep = keep.substring(keep.indexOf(',', keep.length() - 1200) + 1);
		LobbyConfig.set("giftsSeen", keep);
		dev.squadlobby.client.Shop.Item item = dev.squadlobby.client.Shop.byKey(j.get("kind").getAsString() + ":" + j.get("id").getAsString());
		if (item == null) return;
		UUID fromId = null;
		try { fromId = UUID.fromString(j.get("uuid").getAsString()); heardPlayer(from, fromId); } catch (RuntimeException ignored) {}
		Gifts.received(item.kind(), item.id(), from, fromId, false); // opens the gift screen (now, or back in the lobby)
	}

	/** This week's XP of a friend (from their last status, even if they're offline now), or -1 if unknown/hidden. */
	public static int weekXpOf(String name) {
		if (name.equalsIgnoreCase(myName)) return dev.squadlobby.client.Progression.weekXp();
		UUID u = knownUuids.get(name.toLowerCase(Locale.ROOT));
		JsonObject j = u == null ? null : lastKnown.get(u);
		if (j == null || !j.has("wxp")) return -1;
		return dev.squadlobby.client.Progression.weekKey().equals(j.has("wk") ? j.get("wk").getAsString() : "") ? j.get("wxp").getAsInt() : 0;
	}

	/** A friend's level from their last status (-1 if unknown/hidden). */
	public static int lastLevelOf(String name) {
		if (name.equalsIgnoreCase(myName)) return dev.squadlobby.client.Progression.level();
		UUID u = knownUuids.get(name.toLowerCase(Locale.ROOT));
		JsonObject j = u == null ? null : lastKnown.get(u);
		return j == null || !j.has("lvl") ? -1 : j.get("lvl").getAsInt();
	}

	private static final Map<UUID, JsonObject> lastKnown = new ConcurrentHashMap<>();

	// ---- join requests ("ask to join" a friend's squad) ----

	/** Ask an online friend to let you into their squad; they get a popup with ACCEPT. */
	public static void askToJoin(String name) {
		lookupThen(name, target -> {
			if (target == null) { say("Couldn't find " + name); return; }
			JsonObject j = new JsonObject();
			j.addProperty("type", "req");
			j.addProperty("from", myName);
			j.addProperty("uuid", me.toString());
			j.addProperty("code", "");
			relay.publish(inboxTopic(target), seal(userKey(target), j), false);
			say("Asked " + name + " to join their squad");
		});
	}

	public static List<String> joinRequests() {
		long now = System.currentTimeMillis();
		joinRequests.values().removeIf(t -> now - t > 60_000);
		return new ArrayList<>(joinRequests.keySet());
	}

	public static void answerJoinRequest(String name, boolean yes) {
		joinRequests.remove(name);
		if (yes) invite(name);
		rebuildState();
	}

	/** What a friend is up to ("In the lobby", "In a squad 2/4", "In game on mc.example.net"), or null if not online. */
	public static String presenceOf(String name) {
		Profile.Card c = cardOf(name);
		if (!c.online()) return null;
		if (c.inGame() && !c.server().isEmpty()) return c.lan() ? "In a world (home network)" : "In game on " + c.server();
		if (c.afk() && !c.inGame()) return "AFK";
		return c.where();
	}

	/** A friend's profile card (their live status, level, title, bio, servers), or an offline card. */
	public static Profile.Card cardOf(String name) {
		if (name.equalsIgnoreCase(myName)) return myCard();
		UUID u = knownUuids.get(name.toLowerCase(Locale.ROOT));
		if (u == null) return Profile.Card.offline(name);
		Long seen = presence.get(u);
		JsonObject j = presenceData.get(u);
		if (seen == null || j == null || System.currentTimeMillis() - seen > 45_000) return Profile.Card.offline(name);
		return Profile.fromJson(name, j);
	}

	/** Your own card as friends see it. */
	public static Profile.Card myCard() {
		Minecraft mc = Minecraft.getInstance();
		boolean inGame = mc.level != null;
		int n, size;
		synchronized (LOCK) { n = mates.size() + 1; size = maxSize; }
		String srv = currentServer();
		boolean lan = inGame && mc.isLocalServer();
		String where = inGame ? (lan ? "In a world" : mc.isLocalServer() ? "Playing singleplayer" : "In game")
			: n > 1 ? "In a squad " + n + "/" + size : "In the lobby";
		String squadCode;
		int open;
		synchronized (LOCK) { squadCode = publicSquad ? code : ""; open = Math.max(0, maxSize - mates.size() - 1); }
		return Profile.mine(myName, where, srv, lan && !srv.isEmpty(), inGame, afk, squadCode, open);
	}

	/** Ask for a friend's status/profile right away (the friends screen calls this for everyone listed). */
	public static void watch(String name) {
		if (name == null || name.isBlank()) return;
		watchNames.add(name.toLowerCase(Locale.ROOT));
	}

	private static final Set<String> watchNames = ConcurrentHashMap.newKeySet();
	private static final Set<UUID> watched = ConcurrentHashMap.newKeySet();
	private static final Map<UUID, JsonObject> presenceData = new ConcurrentHashMap<>();
	private static volatile boolean presenceDirty;
	private static long lastWatch;

	/** Keeps listening to the status of your friends, recent squadmates and people you message. */
	private static void watchFriends() {
		Set<String> names = new HashSet<>(watchNames);
		for (String f : Friends.all()) names.add(f.toLowerCase(Locale.ROOT));
		for (String f : recentPlayers()) names.add(f.toLowerCase(Locale.ROOT));
		for (String f : Dms.partners()) names.add(f.toLowerCase(Locale.ROOT));
		long now = System.currentTimeMillis();
		for (String n : names) {
			UUID u = knownUuids.get(n);
			if (u == null || !trusted(n)) {
				// look the name up on a separate thread: a slow web lookup must never delay squad heartbeats
				Long failed = lookupFailed.get(n);
				if ((failed == null || now - failed > 600_000) && lookupsRunning.add(n)) {
					LOOKUPS.execute(() -> {
						try { if (uuidFor(n) == null || !trusted(n)) lookupFailed.put(n, System.currentTimeMillis()); }
						finally { lookupsRunning.remove(n); }
					});
				}
				if (u == null) continue;
			}
			if (u.equals(me)) continue;
			if (watched.add(u)) relay.subscribe(presenceTopic(u));
		}
	}

	private static final Map<String, Long> lookupFailed = new ConcurrentHashMap<>();
	private static final Set<String> lookupsRunning = ConcurrentHashMap.newKeySet();
	private static final java.util.concurrent.ExecutorService LOOKUPS = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "Squadfall-Lookup");
		t.setDaemon(true);
		return t;
	});

	/** Your privacy or profile changed: tell friends now instead of at the next heartbeat. */
	public static void profileChanged() { presenceDirty = true; }

	public static UUID uuidOf(String name) {
		return knownUuids.get(name.toLowerCase(Locale.ROOT));
	}

	/** Smallest size the squad can be set to right now (everyone in it has to fit). */
	public static int minSize() {
		synchronized (LOCK) { return Math.max(1, mates.size() + 1); }
	}

	/** Play an emote: your squad sees it too. Empty id stops the current one. */
	public static void emote(String id) {
		if (id != null && !id.isEmpty() && !dev.squadlobby.client.ui.Emotes.unlocked(dev.squadlobby.client.ui.Emotes.Emote.byId(id))) {
			say("That emote unlocks later in the Squadfall Pass");
			return;
		}
		if (id != null && !id.isEmpty()) dev.squadlobby.client.Progression.event("emote", 1);
		myEmote = id == null ? "" : id;
		myEmoteStart = System.currentTimeMillis();
		// a squadmate is already doing this dance: join in on the same beat
		dev.squadlobby.client.ui.Emotes.Emote e = dev.squadlobby.client.ui.Emotes.Emote.byId(myEmote);
		if (e != null && e.durationMs == 0) synchronized (LOCK) {
			for (Mate m : mates.values()) if (myEmote.equals(m.emote) && System.currentTimeMillis() - m.heard < ONLINE_MS) { myEmoteStart = m.emoteStart; break; }
		}
		rebuildState();
		run(PartyClient::publishMe);
	}

	public static String myEmote() { return myEmote; }
	public static long myEmoteStart() { return myEmoteStart; }

	public static int wantedSize() {
		try { return Integer.parseInt(LobbyConfig.get("squadSize", "4")); } catch (NumberFormatException e) { return 4; }
	}

	/** Invite someone by name: works if they're a friend, a recent squadmate, or any Minecraft name. */
	public static void invite(String name) {
		lookupThen(name, target -> {
			if (target == null) { say("Couldn't find a player called " + name); return; }
			if (target.equals(me)) { say("That's you!"); return; }
			boolean unkick;
			synchronized (LOCK) { unkick = kicked.remove(target) != null && me.equals(leader); }
			if (unkick) publishCfg(); // you kicked them earlier: inviting them lets them back in
			JsonObject j = new JsonObject();
			j.addProperty("from", myName);
			j.addProperty("code", code);
			j.addProperty("srv", currentServer()); // so they can jump straight into your game
			byte[] k = userKey(target);
			relay.publish(inboxTopic(target), seal(k, j), false);
			say("Invite sent to " + name + " (they need Squadfall open)");
		});
	}

	/** Which of these names are online with Squadfall (based on their recent heartbeats). */
	public static void checkOnline(List<String> names, Consumer<Set<String>> result) {
		run(() -> {
			Set<String> online = new HashSet<>();
			long now = System.currentTimeMillis();
			int lookups = 0;
			for (String n : names) {
				UUID u = knownUuids.get(n.toLowerCase(Locale.ROOT));
				if (u == null) continue; // unknown names are looked up by watch() on its own thread
				if (u == null) continue;
				dev.squadlobby.client.skins.SkinFetcher.get(u); // their face for the friends list
				relay.subscribe(presenceTopic(u));
				Long seen = presence.get(u);
				if (seen != null && now - seen < 45_000) online.add(n.toLowerCase(Locale.ROOT));
			}
			Minecraft.getInstance().execute(() -> result.accept(online));
		});
	}

	/** Remember a name/uuid pair (from the Minecraft friends list) so invites and presence work. */
	public static void rememberPlayer(String name, UUID uuid) {
		if (name == null || uuid == null) return;
		knownUuids.put(name.toLowerCase(Locale.ROOT), uuid);
		checked.add(name.toLowerCase(Locale.ROOT));
	}

	/** Someone on the relay says this is their name and id. Good enough for a name nobody has yet, but it never replaces one we know. */
	static void heardPlayer(String name, UUID uuid) {
		if (name != null && uuid != null && knownUuids.size() < 5000) knownUuids.putIfAbsent(name.toLowerCase(Locale.ROOT), uuid);
	}

	/** Names whose id came from Mojang or your Minecraft friends list, not just from what a player claimed. */
	private static final Set<String> checked = ConcurrentHashMap.newKeySet();

	/** Can messages for this name go to the id we have? (offline test accounts can't be looked up, so there we take what we heard) */
	private static boolean trusted(String lowerName) {
		return checked.contains(lowerName) || lowerName.equalsIgnoreCase(myName) || me != null && me.version() != 4;
	}

	public static List<String> recentPlayers() {
		List<String> out = new ArrayList<>();
		for (String s : LobbyConfig.get("recentPlayers", "").split(",")) if (!s.isBlank()) out.add(s);
		return out;
	}

	public static long countdownMillis() {
		long d = dropDeadline;
		return d == 0 ? -1 : Math.max(0, d - System.currentTimeMillis());
	}

	/** Share your lobby skin with your squad (shows on their screens within a second). */
	public static void shareSkin(byte[] png, boolean slim) {
		mySkinPng = png;
		mySkinSlim = slim;
		if (relay != null && relay.connected()) run(PartyClient::publishSkin); // otherwise sent when we join a squad
	}

	/** A squadmate's shared lobby skin, or null to fall back to their Minecraft account skin. */
	public static PlayerSkin skinOf(UUID uuid) {
		return skins.get(uuid);
	}

	// ------------------------------------------------------------------ squads

	private static void enterSquad(String newCode, boolean asLeader) {
		synchronized (LOCK) {
			if (!code.isEmpty()) {
				relay.publish(topic + "/m/" + h(me.toString()), new byte[0], true); // clear my member card
				relay.publish(topic + "/skin/" + h(me.toString()), new byte[0], true);
				relay.unsubscribe(topic + "/#");
			}
			code = newCode;
			key = sha(("sqf1-key:" + newCode).getBytes(StandardCharsets.UTF_8));
			topic = "sqf1/s/" + h("squad:" + newCode);
			mates.clear();
			kicked.clear();
			meReady = false;
			leaderCountdown = false;
			dropDeadline = 0;
			joinedAt = System.currentTimeMillis();
			cfgVersion = 0;
			leader = asLeader ? me : null;
			maxSize = asLeader ? wantedSize() : 4;
			publicSquad = asLeader && "1".equals(LobbyConfig.get("squadPublic", "0"));
			modeIp = "";
			modeName = "";
			subscribeSquad();
		}
		if (asLeader) publishCfg();
		publishMe();
		publishSkin();
		rebuildState();
	}

	private static void subscribeSquad() {
		relay.subscribe(topic + "/#");
	}

	private static void tickSquad(long now) {
		boolean changed = false;
		boolean publishCfgNow = false;
		boolean goHome = false;
		synchronized (LOCK) {
			// drop squadmates we haven't heard from
			for (Mate m : mates.values()) if (now - m.heard > GONE_MS) {
				system(m.name + " left the squad");
				Notify.push(Notify.Kind.SQUAD, m.name + " left the squad", "", m.uuid, m.name, "", "left:" + m.uuid, false);
			}
			changed |= mates.values().removeIf(m -> now - m.heard > GONE_MS);
			// if we joined someone's code and nobody's there after a few seconds, tell the player
			if (leader == null && now - joinedAt > 6000) {
				if (mates.isEmpty()) {
					say("No squad found with code " + code);
					goHome = true;
				}
				// squad exists but no leader settings arrived: the earliest-joined member takes charge
				boolean earliest = true;
				for (Mate m : mates.values()) if (now - m.heard < ONLINE_MS && m.joined < joinedAt) earliest = false;
				if (!goHome && earliest) {
					leader = me;
					cfgVersion++;
					publishCfgNow = true;
					SquadLobbyClient.LOGGER.info("No squad leader found, taking charge of {}", code);
				}
			}
			// leader went away: the squadmate with the smallest id takes over
			if (leader != null && !leader.equals(me)) {
				Mate l = mates.get(leader);
				if (l == null || now - l.heard > ONLINE_MS * 2) {
					UUID next = me;
					for (Mate m : mates.values()) if (now - m.heard < ONLINE_MS && m.uuid.compareTo(next) < 0) next = m.uuid;
					if (next.equals(me)) { leader = me; cfgVersion++; publishCfgNow = true; say("You're the squad leader now"); Notify.push(Notify.Kind.SQUAD, "You're the squad leader now", "Your leader left", null, "", "play"); }
				}
			}
			// squad is full (joined late): bounce back home
			if (leader != null && !me.equals(leader) && mates.size() + 1 > maxSize && joinedAt > newestJoin()) {
				say("That squad is full");
				goHome = true;
			}
		}
		if (goHome) { enterSquad(homeCode, true); return; }
		if (publishCfgNow) publishCfg();
		syncModeAndLaunch(now);
		rebuildState();
	}

	private static long newestJoin() {
		long n = 0;
		for (Mate m : mates.values()) n = Math.max(n, m.joined);
		return n;
	}

	/** Leader: keep the squad's mode in sync with the lobby, and start/cancel the drop countdown. */
	private static void syncModeAndLaunch(long now) {
		boolean cfg = false;
		JsonObject go = null;
		synchronized (LOCK) {
			boolean isLeader = me.equals(leader);
			// the mode follows whoever is allowed to pick it, and only when they actually pick a new one
			String ip = LobbyConfig.get("selectedServer", "");
			String name = LobbyConfig.get("selectedServerName", ip);
			boolean picked = lastLocalSel != null && !ip.equals(lastLocalSel);
			lastLocalSel = ip;
			boolean adopt = isLeader && modeIp.isEmpty(); // a fresh leader brings their mode along
			if ((isLeader || allLead) && !ip.isEmpty() && !ip.equals(modeIp) && (picked || adopt)) {
				modeIp = ip;
				modeName = name;
				cfg = true;
				if (leaderCountdown) { leaderCountdown = false; go = cancelMsg(); dropDeadline = 0; }
				if (!isLeader) dropDeadline = 0;
			}
			if (!isLeader) {
				if (cfg) { /* publish below */ }
				else return;
			}
			if (pendingCancel && isLeader) { pendingCancel = false; if (go == null) go = cancelMsg(); }
			if (!isLeader) {
				go = null;
			} else {
			boolean everyoneReady = meReady && !mates.isEmpty();
			for (Mate m : mates.values()) if (!m.ready || now - m.heard > ONLINE_MS) everyoneReady = false;
			if (everyoneReady && !modeIp.isEmpty() && !leaderCountdown) {
				leaderCountdown = true;
				launchSeq++;
				go = new JsonObject();
				go.addProperty("seq", launchSeq);
				go.addProperty("ip", modeIp);
				go.addProperty("name", modeName);
				go.addProperty("in", COUNTDOWN_MS);
				dropIp = modeIp;
				dropName = modeName;
				dropDeadline = now + COUNTDOWN_MS;
			} else if (!everyoneReady && leaderCountdown && dropDeadline != 0) {
				leaderCountdown = false;
				dropDeadline = 0;
				go = cancelMsg();
				say("Countdown stopped");
			}
			}
		}
		if (cfg) publishCfg();
		if (go != null) relay.publish(topic + "/go", seal(key, go), false);
	}

	private static JsonObject cancelMsg() {
		JsonObject c = new JsonObject();
		c.addProperty("seq", launchSeq);
		c.addProperty("cancel", true);
		return c;
	}

	// ------------------------------------------------------------------ publishing

	private static void publishMe() {
		JsonObject j = new JsonObject();
		byte[] k; String t;
		synchronized (LOCK) {
			if (code.isEmpty() || relay == null) return;
			j.addProperty("uuid", me.toString());
			j.addProperty("name", myName);
			j.addProperty("ready", meReady);
			j.addProperty("joined", joinedAt);
			j.addProperty("ts", System.currentTimeMillis());
			j.addProperty("emote", myEmote);
			j.addProperty("game", Minecraft.getInstance().level != null);
			j.addProperty("srv", currentServer());
			j.addProperty("emoteAge", System.currentTimeMillis() - myEmoteStart); // an age, so clocks don't need to match
			j.addProperty("lvl", dev.squadlobby.client.Progression.level());
			j.addProperty("pad", dev.squadlobby.client.Progression.padId());
			j.addProperty("tag", dev.squadlobby.client.Progression.tagId());
			j.addProperty("afk", afk);
			if (dev.squadlobby.client.Admin.broadcast()) j.addProperty("adm", true);
			k = key; t = topic;
		}
		relay.publish(t + "/m/" + h(me.toString()), seal(k, j), true);
	}

	private static void publishCfg() {
		synchronized (LOCK) { cfgVersion++; } // every change gets a newer version than anything seen
		JsonObject j = new JsonObject();
		byte[] k; String t;
		synchronized (LOCK) {
			if (code.isEmpty() || leader == null) return;
			cfgVersion = Math.max(cfgVersion, 1);
			j.addProperty("v", cfgVersion);
			j.addProperty("leader", leader.toString());
			j.addProperty("size", maxSize);
			j.addProperty("all", allLead);
			j.addProperty("pub", publicSquad);
			j.addProperty("ip", modeIp);
			j.addProperty("name", modeName);
			JsonArray ks = new JsonArray();
			long nowK = System.currentTimeMillis();
			kicked.values().removeIf(at -> nowK - at > KICK_MS);
			for (UUID u : kicked.keySet()) ks.add(u.toString());
			j.add("kicked", ks);
			k = key; t = topic;
		}
		relay.publish(t + "/cfg", seal(k, j), true);
	}

	private static void publishSkin() {
		byte[] png = mySkinPng;
		if (png == null || relay == null) return;
		JsonObject j = new JsonObject();
		j.addProperty("png", Base64.getEncoder().encodeToString(png));
		j.addProperty("slim", mySkinSlim);
		byte[] k; String t;
		synchronized (LOCK) {
			if (code.isEmpty()) return;
			k = key; t = topic;
		}
		relay.publish(t + "/skin/" + h(me.toString()), seal(k, j), true);
	}

	private static void publishPresence() {
		if (me == null) return;
		JsonObject j;
		if (!Profile.showOnline()) { // "appear offline": friends just see you as offline
			j = new JsonObject();
			j.addProperty("ts", System.currentTimeMillis());
			j.addProperty("off", true);
		} else {
			j = Profile.toJson(myCard());
			j.addProperty("name", myName);
			if (Profile.showLevel()) {
				j.addProperty("wxp", dev.squadlobby.client.Progression.weekXp());
				j.addProperty("wk", dev.squadlobby.client.Progression.weekKey());
			}
		}
		relay.publish(presenceTopic(me), seal(userKey(me), j), true); // kept on the relay: friends see you right away
	}

	// ------------------------------------------------------------------ receiving

	private static void onRelayMessage(String t, byte[] payload, boolean retained) {
		if (me == null) return;
		try {
			String inbox = inboxTopic(me);
			if (t.equals(inbox) || t.startsWith(inbox + "/")) { if (payload.length > 0) onInvite(t, payload); return; }
			if (t.startsWith("sqf1/p/")) { onPresence(t, payload, retained); return; }
			if (t.startsWith(Admins.TOPIC_PREFIX)) { Admins.onMessage(t, payload); return; }
			byte[] k; String sq;
			synchronized (LOCK) { k = key; sq = topic; }
			if (sq.isEmpty() || !t.startsWith(sq + "/")) return;
			String sub = t.substring(sq.length() + 1);
			if (payload.length == 0) { // a squadmate's card was cleared: they left (or their game closed)
				if (sub.startsWith("m/") && !retained) onMemberGone(sub.substring(2));
				return;
			}
			JsonObject j = open(k, payload);
			if (j == null) return;
			clean(j, !sub.equals("cfg") && !sub.equals("go")); // (there "name" is a server's name)
			if (sub.startsWith("m/")) onMember(j, retained);
			else if (sub.equals("cfg")) onCfg(j);
			else if (sub.equals("go")) onGo(j);
			else if (sub.startsWith("skin/")) onSkin(j, sub.substring(5), 4);
			else if (sub.equals("chat")) onChat(j);
			else if (sub.equals("react")) onReact(j);
		} catch (RuntimeException e) {
			SquadLobbyClient.LOGGER.debug("bad squad message", e);
		}
	}

	/** Someone's member card was cleared (they left the squad or closed the game): take them out now. */
	private static void onMemberGone(String hashedUuid) {
		String name = null;
		UUID gone = null;
		synchronized (LOCK) {
			for (Mate m : mates.values()) if (h(m.uuid.toString()).equals(hashedUuid)) { gone = m.uuid; name = m.name; }
			if (gone == null) return;
			mates.remove(gone);
		}
		system(name + " left the squad");
		Notify.push(Notify.Kind.SQUAD, name + " left the squad", "", gone, name, "", "left:" + gone, false);
		presenceDirty = true;
		rebuildState();
	}

	private static void onMember(JsonObject j, boolean retained) {
		UUID u = UUID.fromString(j.get("uuid").getAsString());
		if (u.equals(me)) return;
		if (Admins.banned(u)) return; // banned by a Squadfall admin
		long ts = j.get("ts").getAsLong(), now = System.currentTimeMillis();
		// An old stored card (from a game that crashed) is ignored. Live heartbeats always count, even if their
		// computer's clock is off: comparing clocks between two computers used to hide people who'd joined.
		if (retained && Math.abs(now - ts) > GONE_MS) return;
		long offset = retained ? 0 : now - ts; // their clock -> ours
		synchronized (LOCK) {
			Long kickedAt = kicked.get(u);
			if (kickedAt != null && now - kickedAt < KICK_MS) return;
			if (Social.blocked(j.get("name").getAsString()) && me.equals(leader)) { exec.execute(() -> kick(u)); return; }
			boolean isNew = !mates.containsKey(u);
			if (isNew && mates.size() >= MAX_SIZE * 2) return; // (a few extra may show for a moment while a full squad sends them back)
			Mate m = mates.computeIfAbsent(u, Mate::new);
			boolean wasReady = m.ready;
			m.name = j.get("name").getAsString();
			m.ready = j.get("ready").getAsBoolean();
			if (isNew) {
				presenceDirty = true;
				system(m.name + " joined the squad");
				dev.squadlobby.client.Progression.event("squadmate", 1);
				dev.squadlobby.client.Sfx.invite();
				String title = me.equals(leader) ? m.name + " joined your squad" : u.equals(leader) ? "You joined " + m.name + "'s squad" : m.name + " joined the squad";
				Notify.push(Notify.Kind.SQUAD, title, "Squad: " + (mates.size() + 1) + "/" + maxSize, u, m.name, "");
			} else if (m.ready && !wasReady) {
				dev.squadlobby.client.Sfx.ready();
				if (Notify.inGame()) {
					int ready = meReady ? 1 : 0;
					for (Mate x : mates.values()) if (x.ready) ready++;
					Notify.toast(Notify.Kind.READY, m.name + " is ready", ready + "/" + (mates.size() + 1) + " ready - Esc > SQUADFALL > PLAY", u, "ready");
				}
			}
			if (!retained) m.offset = offset;
			m.joined = j.has("joined") ? j.get("joined").getAsLong() + m.offset : now;
			m.heard = now;
			m.inGame = j.has("game") && j.get("game").getAsBoolean();
			m.server = j.has("srv") ? j.get("srv").getAsString() : "";
			if (j.has("lvl")) m.level = Math.clamp(j.get("lvl").getAsInt(), 1, 999);
			if (j.has("pad")) m.pad = j.get("pad").getAsString();
			if (j.has("tag")) m.tag = j.get("tag").getAsString();
			m.afk = j.has("afk") && j.get("afk").getAsBoolean();
			m.admin = j.has("adm") && j.get("adm").getAsBoolean() && dev.squadlobby.client.Admin.isAdmin(m.name, u);
			String em = j.has("emote") ? j.get("emote").getAsString() : "";
			long start = now - (j.has("emoteAge") ? j.get("emoteAge").getAsLong() : 0);
			// heartbeats repeat the same emote: keep its start steady so the animation doesn't jump
			if (!em.equals(m.emote) || Math.abs(start - m.emoteStart) > 1500) { m.emote = em; m.emoteStart = start; }
		}
		heardPlayer(j.get("name").getAsString(), u);
		rebuildState();
	}

	private static void onCfg(JsonObject j) {
		long v = j.get("v").getAsLong();
		boolean kickedMe = false;
		synchronized (LOCK) {
			UUID claimed = UUID.fromString(j.get("leader").getAsString());
			if (v < cfgVersion) return;
			// same version from a different leader: keep the current one unless the other id sorts first
			if (v == cfgVersion && leader != null && !claimed.equals(leader) && claimed.compareTo(leader) > 0) return;
			if (!claimed.equals(leader)) {
				SquadLobbyClient.LOGGER.info("Squad {} leader is now {}", code, claimed);
				if (claimed.equals(me) && leader != null) {
					say("You're the squad leader now");
					leaderCountdown = false;
					dropDeadline = 0; // you run the countdown from here
					Notify.push(Notify.Kind.SQUAD, "You're the squad leader now", "You pick the mode and start the drop", null, "", "play");
				}
			}
			cfgVersion = v;
			leader = UUID.fromString(j.get("leader").getAsString());
			maxSize = Math.clamp(j.get("size").getAsInt(), 1, MAX_SIZE);
			allLead = j.has("all") && j.get("all").getAsBoolean();
			publicSquad = j.has("pub") && j.get("pub").getAsBoolean();
			String newIp = j.get("ip").getAsString();
			if (!newIp.equals(modeIp) && !newIp.isEmpty() && !claimed.equals(me) && !mates.isEmpty() && Notify.inGame()) {
				String nm = j.get("name").getAsString();
				Notify.push(Notify.Kind.READY, "Squad mode: " + (nm.isEmpty() ? newIp : nm), "Ready up from here: Esc > SQUADFALL > PLAY", claimed, "", "play", "mode", true);
			}
			if (!newIp.equals(modeIp) && dropDeadline != 0) dropDeadline = 0;
			if (!newIp.equals(modeIp) && leaderCountdown) { leaderCountdown = false; pendingCancel = true; }
			modeIp = newIp;
			modeName = j.get("name").getAsString();
			kicked.clear();
			for (var e : j.getAsJsonArray("kicked")) {
				UUID u = UUID.fromString(e.getAsString());
				kicked.put(u, System.currentTimeMillis());
				mates.remove(u);
				if (u.equals(me)) kickedMe = true;
			}
		}
		if (kickedMe) {
			say("You were removed from the squad");
			Notify.push(Notify.Kind.SQUAD, "You were removed from the squad", "You're back in your own squad", null, "", "");
			run(() -> enterSquad(homeCode, true));
			return;
		}
		rebuildState();
	}

	private static void onGo(JsonObject j) {
		synchronized (LOCK) {
			if (me.equals(leader)) return; // the leader runs its own countdown
			if (j.has("cancel")) {
				if (dropDeadline != 0) say("Countdown stopped");
				dropDeadline = 0;
				return;
			}
			if (!meReady) return; // a drop only starts when everyone is ready, you included
			dropIp = j.get("ip").getAsString();
			dropName = j.get("name").getAsString();
			dropDeadline = System.currentTimeMillis() + Math.clamp(j.get("in").getAsLong(), 1_000, 10_000);
		}
	}

	private static void onSkin(JsonObject j, String hashedUuid, int triesLeft) {
		UUID owner = null;
		synchronized (LOCK) {
			for (UUID u : mates.keySet()) if (h(u.toString()).equals(hashedUuid)) owner = u;
		}
		if (owner == null) {
			// card might arrive before the member card: retry shortly
			if (triesLeft > 0) exec.schedule(() -> onSkin(j, hashedUuid, triesLeft - 1), 1500, TimeUnit.MILLISECONDS);
			return;
		}
		String b64 = j.get("png").getAsString();
		int hash = (b64.hashCode() * 31) + (j.get("slim").getAsBoolean() ? 1 : 0);
		if (Integer.valueOf(hash).equals(skinHashes.get(owner))) return;
		skinHashes.put(owner, hash);
		byte[] png = Base64.getDecoder().decode(b64);
		if (!dev.squadlobby.client.skins.SkinFetcher.isSkin(png)) return;
		boolean slim = j.get("slim").getAsBoolean();
		UUID u = owner;
		Minecraft.getInstance().execute(() -> {
			try {
				skins.put(u, dev.squadlobby.client.skins.SkinFetcher.registerNow(u, png, slim, "squad_skins/").skin());
			} catch (Exception e) {
				SquadLobbyClient.LOGGER.debug("bad squad skin", e);
			}
		});
	}

	private static void onInvite(String t, byte[] payload) {
		if (!inboxAllowed()) return;
		JsonObject j = open(userKey(me), payload);
		if (j == null) return;
		clean(j, true);
		String c = j.has("code") ? j.get("code").getAsString() : "", from = j.get("from").getAsString();
		String type = j.has("type") ? j.get("type").getAsString() : "invite";
		if (type.equals("dm") || type.equals("box")) {
			Dms.onIncoming(j);
			if (type.equals("box") && t.contains("/m/")) relay.publish(t, new byte[0], true); // got them: take the messages off the relay
			return;
		}
		if (type.equals("rcpt")) { Dms.onReceipt(j); return; }
		if (type.equals("acmd")) { Admins.onCommand(j, t); return; }      // (signed: checked inside)
		if (type.equals("akey")) { Admins.onAdminKey(j, t); return; }
		if (type.equals("aack")) { Admins.onAck(j); return; }
		if (type.equals("gift")) {
			if (!Social.blocked(from) && !Admins.bannedName(from)) onGift(j);
			relay.publish(t, new byte[0], true); // got it: take it off the relay
			return;
		}
		if (Social.blocked(from) || Admins.bannedName(from)) return;
		if (type.equals("req")) {
			if (Notify.chatLines()) InGame.joinRequest(from);
			joinRequests.put(from, System.currentTimeMillis());
			UUID reqId = null;
			try { reqId = j.has("uuid") ? UUID.fromString(j.get("uuid").getAsString()) : null; } catch (IllegalArgumentException ignored) {}
			if (!Social.muted(from)) Notify.push(Notify.Kind.REQUEST, from + " wants to join your squad", "LET IN from the Squadfall menu (Esc > SQUADFALL)", reqId, from, "");
			heardPlayer(from, reqId);
			say(from + " wants to join your squad!");
			rebuildState();
			return;
		}
		if (!c.matches("[A-Z0-9]{6}")) return; // not a squad code
		synchronized (LOCK) {
			if (c.equals(code)) return;
			invitesIn.put(c, System.currentTimeMillis());
			inviteFrom.put(c, from);
		}
		say(from + " invited you to their squad!");
		if (!Social.muted(from)) dev.squadlobby.client.Sfx.invite();
		String srv = j.has("srv") ? j.get("srv").getAsString() : "";
		boolean quiet = Social.muted(from) || (Notify.inGame() && !Social.inGameInvites());
		if (!quiet && Notify.chatLines()) InGame.invite(from, c, srv);
		if (!quiet) Notify.push(Notify.Kind.INVITE, from + " invited you to their squad", srv.isEmpty() ? "JOIN from the Squadfall menu" : "They're playing on " + srv + " - JOIN from the Squadfall menu",
			uuidOf(from), from, c + "|" + srv);
		else Notify.push(Notify.Kind.INVITE, from + " invited you to their squad", "", uuidOf(from), from, c + "|" + srv, null, true);
		rebuildState();
	}

	private static void onPresence(String t, byte[] payload, boolean retained) {
		for (UUID u : new HashSet<>(knownUuids.values())) {
			if (t.equals(presenceTopic(u))) {
				if (payload.length == 0) { presence.remove(u); return; }
				JsonObject p = open(userKey(u), payload);
				if (p == null) return;
				clean(p, true);
				long ts = p.has("ts") ? p.get("ts").getAsLong() : 0, now = System.currentTimeMillis();
				if (!p.has("off")) lastKnown.put(u, p); // (for the weekly leaderboard, even when they're offline now)
				if (Admins.banned(u)) { presence.remove(u); return; }
				// a stored status older than a minute = they left; a live one always counts (their clock may be off)
				if (p.has("off") || retained && Math.abs(now - ts) > 60_000) { presence.remove(u); return; }
				Long before = presence.get(u);
				if ((before == null || now - before > 45_000) && now - startedAt > 20_000 && p.has("name")) {
					String who = p.get("name").getAsString();
					if (Social.isFriend(who) && !Social.muted(who)) {
						String where = p.has("srv") ? "Playing on " + p.get("srv").getAsString() : p.has("where") ? p.get("where").getAsString() : "Online";
						Notify.push(Notify.Kind.FRIEND, who + " is online", where, u, who, "", "online:" + u, true);
					}
				}
				presence.put(u, now);
				presenceData.put(u, p);
				if (p.has("where")) presenceInfo.put(u, p.get("where").getAsString());
				return;
			}
		}
	}

	// ------------------------------------------------------------------ snapshot for the UI

	private static void rebuildState() {
		State s;
		synchronized (LOCK) {
			long now = System.currentTimeMillis();
			invitesIn.values().removeIf(at -> now - at > 60_000);
			List<Invite> invites = new ArrayList<>();
			for (String c : invitesIn.keySet()) invites.add(new Invite(c, inviteFrom.getOrDefault(c, "?")));
			if (me == null || code.isEmpty()) {
				state = new State(me, null, invites);
				return;
			}
			List<Member> members = new ArrayList<>();
			members.add(new Member(me, myName, meReady, true, myEmote, myEmoteStart, Minecraft.getInstance().level != null));
			for (Mate m : mates.values()) members.add(new Member(m.uuid, m.name, m.ready, now - m.heard < ONLINE_MS, m.emote, m.emoteStart, m.inGame));
			UUID l = leader != null ? leader : me;
			long in = dropDeadline == 0 ? -1 : Math.max(0, dropDeadline - now);
			Party p = new Party(code, l, code, maxSize, modeIp, modeName, launchSeq, in, dropIp, dropName, members, allLead, publicSquad);
			s = new State(me, p, invites);
		}
		state = s;
		rememberSquadmates(s);
	}

	private static void rememberSquadmates(State s) {
		List<String> recent = recentPlayers();
		boolean changed = false;
		for (Member m : s.others()) {
			heardPlayer(m.name(), m.uuid());
			if (!recent.isEmpty() && recent.getFirst().equalsIgnoreCase(m.name())) continue;
			recent.removeIf(n -> n.equalsIgnoreCase(m.name()));
			recent.addFirst(m.name());
			changed = true;
		}
		if (changed) {
			while (recent.size() > 12) recent.removeLast();
			LobbyConfig.set("recentPlayers", String.join(",", recent));
			saveKnownUuids();
		}
	}

	private static volatile long lastDropAt;

	/** When the last squad drop started (0 = never). */
	public static long lastDropAt() { return lastDropAt; }

	/** Is a squadmate playing on the same server/world as you right now? (squad playtime bonus) */
	public static boolean squadmateHere() {
		String here = currentServer();
		if (here.isEmpty()) return false;
		synchronized (LOCK) {
			for (Mate m : mates.values()) if (m.inGame && here.equalsIgnoreCase(m.server)) return true;
		}
		return false;
	}

	private static void tickDrop(Minecraft mc) {
		long d = dropDeadline;
		if (d == 0 || System.currentTimeMillis() < d) return;
		dropDeadline = 0;
		boolean ready;
		synchronized (LOCK) { ready = meReady; meReady = false; leaderCountdown = false; }
		if (!ready) return; // you only ever leave for a server you readied up for
		lastDropAt = System.currentTimeMillis();
		run(() -> { publishMe(); rebuildState(); });
		LaunchListener l = launchListener;
		if (l != null && !dropIp.isEmpty()) {
			dev.squadlobby.client.Sfx.drop();
			dev.squadlobby.client.Progression.event("drop", 1);
			if (state.inSquad()) dev.squadlobby.client.Progression.event("squaddrop", 1);
			l.onLaunch(dropIp, dropName);
		}
	}

	// ------------------------------------------------------------------ helpers

	private static void run(Runnable r) {
		if (exec == null) return;
		exec.execute(() -> {
			try {
				if (relay == null || !relay.connected() || me == null) { say("Squads are offline (no internet?)"); return; }
				r.run();
			} catch (RuntimeException e) {
				SquadLobbyClient.LOGGER.debug("squad action failed", e);
			}
		});
	}

	private static String newCode() {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < 6; i++) sb.append(CODE_CHARS.charAt(RNG.nextInt(CODE_CHARS.length())));
		return sb.toString();
	}

	private static UUID uuidFor(String name) {
		UUID known = knownUuids.get(name.toLowerCase(Locale.ROOT)), u;
		if (known != null && trusted(name.toLowerCase(Locale.ROOT))) return known;
		try { // public Mojang name lookup
			HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create("https://api.mojang.com/users/profiles/minecraft/"
				+ java.net.URLEncoder.encode(name, StandardCharsets.UTF_8))).timeout(Duration.ofSeconds(6)).GET().build(), HttpResponse.BodyHandlers.ofString());
			if (r.statusCode() != 200) { // Mojang's older endpoint can rate-limit: try the newer one
				r = HTTP.send(HttpRequest.newBuilder(URI.create("https://api.minecraftservices.com/minecraft/profile/lookup/name/"
					+ java.net.URLEncoder.encode(name, StandardCharsets.UTF_8))).timeout(Duration.ofSeconds(6)).GET().build(), HttpResponse.BodyHandlers.ofString());
				if (r.statusCode() != 200) return known;
			}
			String id = JsonParser.parseString(r.body()).getAsJsonObject().get("id").getAsString();
			u = UUID.fromString(id.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5"));
			rememberPlayer(name, u);
			return u;
		} catch (Exception e) {
			return known;
		}
	}

	private static void loadKnownUuids() {
		for (String pair : LobbyConfig.get("knownPlayers", "").split(",")) {
			int i = pair.indexOf('=');
			if (i > 0) try { knownUuids.putIfAbsent(pair.substring(0, i), UUID.fromString(pair.substring(i + 1))); } catch (IllegalArgumentException ignored) {}
		}
	}

	private static void saveKnownUuids() {
		StringBuilder sb = new StringBuilder();
		int n = 0;
		for (var e : knownUuids.entrySet()) {
			if (n++ > 60) break;
			if (!sb.isEmpty()) sb.append(',');
			sb.append(e.getKey()).append('=').append(e.getValue());
		}
		LobbyConfig.set("knownPlayers", sb.toString());
	}

	/**
	 * Anyone can send to the relays, so text is cut to a sane length and loses control characters and colour codes, and
	 * player names keep only name characters, before anything reaches your screen, chat or settings file.
	 */
	private static void clean(JsonObject j, boolean nameIsPlayer) {
		for (var e : j.entrySet()) {
			if (!(e.getValue() instanceof JsonPrimitive p) || !p.isString() || e.getKey().equals("png")) continue;
			boolean player = e.getKey().equals("from") || nameIsPlayer && e.getKey().equals("name");
			e.setValue(new JsonPrimitive(player ? cleanName(p.getAsString()) : cleanText(p.getAsString(), 500)));
		}
	}

	static String cleanText(String s, int max) {
		String t = s.length() > max ? s.substring(0, max) : s;
		return t.replaceAll("[\\p{Cntrl}\u00a7\u202a-\u202e\u2066-\u2069]", "");
	}

	private static String cleanName(String s) {
		String n = (s.length() > 64 ? s.substring(0, 64) : s).replaceAll("[^A-Za-z0-9_.+-]", "");
		return n.isEmpty() ? "?" : n.length() > 16 ? n.substring(0, 16) : n;
	}

	private static long inboxWindow;
	private static int inboxCount;

	/** At most 60 inbox messages per 10 seconds: nobody can bury you in pop-ups. Stored ones come again next time. */
	private static synchronized boolean inboxAllowed() {
		long now = System.currentTimeMillis();
		if (now - inboxWindow > 10_000) { inboxWindow = now; inboxCount = 0; }
		return ++inboxCount <= 60;
	}

	private static String inboxTopic(UUID u) { return "sqf1/u/" + h("inbox:" + u) ; }
	private static String presenceTopic(UUID u) { return "sqf1/p/" + h("presence:" + u); }
	private static byte[] userKey(UUID u) { return sha(("sqf1-user:" + u).getBytes(StandardCharsets.UTF_8)); }

	static byte[] sha(byte[] in) {
		try { return MessageDigest.getInstance("SHA-256").digest(in); } catch (Exception e) { throw new IllegalStateException(e); }
	}

	static String h(String s) {
		byte[] d = sha(("sqf1:" + s).getBytes(StandardCharsets.UTF_8));
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < 10; i++) sb.append(String.format("%02x", d[i]));
		return sb.toString();
	}

	/** AES-GCM encrypt: [12-byte iv][ciphertext]. */
	static byte[] seal(byte[] key32, JsonObject json) {
		try {
			byte[] iv = new byte[12];
			RNG.nextBytes(iv);
			Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
			c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key32, 0, 16, "AES"), new GCMParameterSpec(128, iv));
			byte[] ct = c.doFinal(json.toString().getBytes(StandardCharsets.UTF_8));
			byte[] out = new byte[12 + ct.length];
			System.arraycopy(iv, 0, out, 0, 12);
			System.arraycopy(ct, 0, out, 12, ct.length);
			return out;
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	/** Decrypts a message; null if it wasn't made with this key (or was tampered with). */
	static JsonObject open(byte[] key32, byte[] data) {
		if (key32 == null || data.length < 29) return null;
		try {
			Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
			c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key32, 0, 16, "AES"), new GCMParameterSpec(128, data, 0, 12));
			byte[] pt = c.doFinal(data, 12, data.length - 12);
			return JsonParser.parseString(new String(pt, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (Exception e) {
			return null;
		}
	}
}
