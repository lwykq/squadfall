package dev.squadlobby.client.party;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.squadlobby.client.LobbyConfig;
import dev.squadlobby.client.SquadLobbyClient;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Private messages between friends, reliable even when the other person isn't online right now:
 *  - every message is sent straight away, AND kept in a small "mailbox" on the public relay, so it arrives the
 *    next time they start Squadfall. The mailbox key comes from the receiver's public player id, so this is not a
 *    secret channel: the screens tell players not to share anything personal;
 *  - the receiver answers with receipts, so you see Sent / Delivered / Seen;
 *  - your conversations are saved on your computer (squadlobby/messages.json).
 */
public final class Dms {
	private Dms() {}

	public static final int SENT = 0, DELIVERED = 1, SEEN = 2;
	private static final int MAILBOX_SIZE = 20, HISTORY_SIZE = 600;

	/** One private message. peer = the other person's name; mine = you sent it. */
	public static final class Msg {
		public final String id, peer, text;
		public final UUID peerId;
		public final boolean mine;
		public final long time;
		public volatile int status;
		volatile boolean seenSent;

		Msg(String id, String peer, UUID peerId, boolean mine, String text, long time, int status) {
			this.id = id; this.peer = peer; this.peerId = peerId; this.mine = mine; this.text = text; this.time = time; this.status = status;
		}
	}

	private static final List<Msg> history = new ArrayList<>();          // guarded by itself
	private static final Set<String> ids = new HashSet<>();
	private static final Map<String, Integer> unread = new ConcurrentHashMap<>();
	private static boolean loaded;
	private static volatile int version;

	public static int version() { return version; }

	// ---------------------------------------------------------------- reading (screens)

	public static List<Msg> conversation(String name) {
		load();
		List<Msg> out = new ArrayList<>();
		synchronized (history) { for (Msg m : history) if (m.peer.equalsIgnoreCase(name)) out.add(m); }
		return out;
	}

	/** People you've messaged or who messaged you, most recent first. */
	public static List<String> partners() {
		load();
		LinkedHashSet<String> names = new LinkedHashSet<>();
		synchronized (history) {
			for (int i = history.size() - 1; i >= 0; i--) {
				String p = history.get(i).peer;
				boolean dup = false;
				for (String n : names) if (n.equalsIgnoreCase(p)) { dup = true; break; }
				if (!dup) names.add(p);
			}
		}
		return new ArrayList<>(names);
	}

	public static int unread(String name) { return unread.getOrDefault(name.toLowerCase(Locale.ROOT), 0); }

	public static int totalUnread() {
		int n = 0;
		for (int v : unread.values()) n += v;
		return n;
	}

	/** You opened the conversation: clear the badge and tell them you've seen their messages. */
	public static void markRead(String name) {
		unread.remove(name.toLowerCase(Locale.ROOT));
		List<String> seenIds = new ArrayList<>();
		UUID from = null;
		synchronized (history) {
			for (Msg m : history) if (!m.mine && m.peer.equalsIgnoreCase(name) && !m.seenSent && m.id != null && m.peerId != null) {
				m.seenSent = true;
				seenIds.add(m.id);
				from = m.peerId;
			}
		}
		if (!seenIds.isEmpty()) { UUID to = from; PartyClient.runAsync(() -> sendReceipt(to, seenIds, SEEN)); save(); }
	}

	// ---------------------------------------------------------------- sending

	public static void send(String name, String text) {
		load();
		String t = text.strip();
		if (t.isEmpty()) return;
		if (t.length() > 160) t = t.substring(0, 160);
		if (Social.blocked(name)) { PartyClient.say("You blocked " + name + ". Unblock them on their profile to message them."); return; }
		String msg = t;
		String id = Long.toHexString(System.currentTimeMillis()) + Integer.toHexString(PartyClient.RNG_INT());
		UUID known = PartyClient.uuidOf(name);
		Msg m = new Msg(id, name, known, true, msg, System.currentTimeMillis(), SENT);
		add(m);
		PartyClient.showDm("You to " + name, msg, null);
		dev.squadlobby.client.Progression.event("dm", 1);
		PartyClient.lookupThen(name, target -> {
			if (target == null) { PartyClient.say("Couldn't find a Minecraft player called " + name); return; }
			JsonObject j = new JsonObject();
			j.addProperty("type", "dm");
			j.addProperty("from", PartyClient.myName());
			j.addProperty("uuid", PartyClient.myId().toString());
			j.addProperty("code", "");
			j.addProperty("text", msg);
			j.addProperty("id", id);
			PartyClient.toInbox(target, j);  // straight away (they're online)
			publishMailbox(target, name);     // and waiting for them (they're offline / reconnecting)
		});
	}

	/** Re-posts your undelivered messages to this person into their mailbox (kept on the relay until they get them). */
	private static void publishMailbox(UUID target, String name) {
		JsonArray arr = new JsonArray();
		List<Msg> mine = new ArrayList<>();
		synchronized (history) {
			for (Msg m : history) if (m.mine && m.status == SENT && (target.equals(m.peerId) || m.peer.equalsIgnoreCase(name))) mine.add(m); // (only what they don't have yet)
		}
		for (Msg m : mine.subList(Math.max(0, mine.size() - MAILBOX_SIZE), mine.size())) {
			JsonObject o = new JsonObject();
			o.addProperty("id", m.id);
			o.addProperty("text", m.text);
			o.addProperty("ts", m.time);
			arr.add(o);
		}
		JsonObject box = new JsonObject();
		box.addProperty("type", "box");
		box.addProperty("from", PartyClient.myName());
		box.addProperty("uuid", PartyClient.myId().toString());
		box.addProperty("code", "");
		box.add("msgs", arr);
		PartyClient.toMailbox(target, box);
	}

	private static void sendReceipt(UUID to, List<String> msgIds, int kind) {
		if (to == null || msgIds.isEmpty()) return;
		JsonObject j = new JsonObject();
		j.addProperty("type", "rcpt");
		j.addProperty("from", PartyClient.myName());
		j.addProperty("uuid", PartyClient.myId().toString());
		j.addProperty("code", "");
		j.addProperty("kind", kind);
		JsonArray a = new JsonArray();
		for (String s : msgIds) a.add(s);
		j.add("ids", a);
		PartyClient.toInbox(to, j);
	}

	// ---------------------------------------------------------------- receiving (relay thread)

	/** A "dm" (live) or "box" (mailbox) from someone. */
	static void onIncoming(JsonObject j) {
		load();
		String from = j.get("from").getAsString();
		UUID fromId = null;
		try { fromId = UUID.fromString(j.get("uuid").getAsString()); PartyClient.heardPlayer(from, fromId); } catch (RuntimeException ignored) {}
		if (Social.blocked(from) || Admins.bannedName(from) || Admins.banned(fromId)) return;
		List<String> got = new ArrayList<>();
		if ("box".equals(j.get("type").getAsString())) {
			JsonArray msgs = j.getAsJsonArray("msgs");
			for (int i = Math.max(0, msgs.size() - MAILBOX_SIZE); i < msgs.size(); i++) {
				JsonObject o = msgs.get(i).getAsJsonObject();
				String id = PartyClient.cleanText(o.get("id").getAsString(), 40);
				if (receive(id, from, fromId, o.get("text").getAsString(), o.has("ts") ? o.get("ts").getAsLong() : System.currentTimeMillis(), true)) got.add(id);
				else got.add(id); // already had it: still confirm delivery (receipts are cheap and idempotent)
			}
		} else {
			String id = j.has("id") ? j.get("id").getAsString() : null; // older Squadfall versions send no id
			receive(id, from, fromId, j.get("text").getAsString(), System.currentTimeMillis(), false);
			if (id != null) got.add(id);
		}
		if (fromId != null && !got.isEmpty()) sendReceipt(fromId, got, DELIVERED);
	}

	private static boolean receive(String id, String from, UUID fromId, String text, long time, boolean fromMailbox) {
		synchronized (history) {
			if (id != null && ids.contains(id)) return false;
		}
		text = PartyClient.cleanText(text, 160);
		Msg m = new Msg(id, from, fromId, false, text, Math.min(time, System.currentTimeMillis()), DELIVERED);
		add(m);
		unread.merge(from.toLowerCase(Locale.ROOT), 1, Integer::sum);
		if (!Social.muted(from)) {
			PartyClient.showDm(from + " (to you)", text, fromId);
			dev.squadlobby.client.Sfx.message();
			// pop-up (in game too, unless you turned private messages off for games)
			boolean inGame = dev.squadlobby.client.ui.Notify.inGame();
			Social.InGameMessages mode = Social.inGameMessages();
			boolean quiet = inGame && (mode == Social.InGameMessages.OFF || (mode == Social.InGameMessages.FRIENDS && !Social.isFriend(from)));
			if (!quiet) dev.squadlobby.client.ui.Notify.push(dev.squadlobby.client.ui.Notify.Kind.MESSAGE, from + (fromMailbox ? " (while you were away)" : ""),
				text, fromId, from, "", "dm:" + from.toLowerCase(Locale.ROOT), true);
		}
		return true;
	}

	static void onReceipt(JsonObject j) {
		int kind = j.get("kind").getAsInt();
		Set<String> got = new HashSet<>();
		for (JsonElement e : j.getAsJsonArray("ids")) got.add(e.getAsString());
		boolean changed = false;
		synchronized (history) {
			for (Msg m : history) if (m.mine && got.contains(m.id) && m.status < kind) { m.status = kind; changed = true; }
		}
		if (changed) { version++; save(); }
	}

	// ---------------------------------------------------------------- storage

	private static void add(Msg m) {
		synchronized (history) {
			history.add(m);
			if (m.id != null) ids.add(m.id);
			while (history.size() > HISTORY_SIZE) {
				Msg old = history.removeFirst();
				if (old.id != null) ids.remove(old.id);
			}
		}
		version++;
		save();
	}

	private static Path file() { return LobbyConfig.dir().resolve("messages.json"); }

	private static synchronized void load() {
		if (loaded) return;
		loaded = true;
		try {
			if (!Files.exists(file())) return;
			JsonArray arr = JsonParser.parseString(Files.readString(file(), StandardCharsets.UTF_8)).getAsJsonArray();
			synchronized (history) {
				for (JsonElement e : arr) {
					JsonObject o = e.getAsJsonObject();
					UUID pid = null;
					try { if (o.has("pid")) pid = UUID.fromString(o.get("pid").getAsString()); } catch (IllegalArgumentException ignored) {}
					Msg m = new Msg(o.has("id") ? o.get("id").getAsString() : null, o.get("peer").getAsString(), pid,
						o.get("mine").getAsBoolean(), o.get("text").getAsString(), o.get("ts").getAsLong(), o.has("st") ? o.get("st").getAsInt() : DELIVERED);
					m.seenSent = o.has("ss") && o.get("ss").getAsBoolean();
					history.add(m);
					if (m.id != null) ids.add(m.id);
					if (pid != null) PartyClient.rememberPlayer(m.peer, pid);
				}
			}
		} catch (Exception e) {
			SquadLobbyClient.LOGGER.warn("Could not read saved messages", e);
		}
	}

	private static void save() {
		JsonArray arr = new JsonArray();
		synchronized (history) {
			for (Msg m : history) {
				JsonObject o = new JsonObject();
				if (m.id != null) o.addProperty("id", m.id);
				o.addProperty("peer", m.peer);
				if (m.peerId != null) o.addProperty("pid", m.peerId.toString());
				o.addProperty("mine", m.mine);
				o.addProperty("text", m.text);
				o.addProperty("ts", m.time);
				o.addProperty("st", m.status);
				if (m.seenSent) o.addProperty("ss", true);
				arr.add(o);
			}
		}
		try {
			Files.createDirectories(file().getParent());
			Files.writeString(file(), arr.toString(), StandardCharsets.UTF_8);
		} catch (Exception e) {
			SquadLobbyClient.LOGGER.debug("Could not save messages", e);
		}
	}
}
