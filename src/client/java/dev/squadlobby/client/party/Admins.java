package dev.squadlobby.client.party;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.squadlobby.client.Admin;
import dev.squadlobby.client.LobbyConfig;
import dev.squadlobby.client.Progression;
import dev.squadlobby.client.SquadLobbyClient;
import dev.squadlobby.client.ui.Notify;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Squadfall admin powers over other players, made safe with digital signatures.
 *
 * The owner (friedalez) has a private key that only exists on their computer (~/.squadfall/owner.key); every copy
 * of the mod has the matching public key built in. The owner signs one shared "admin state" (who's an admin, who's
 * banned) that every player checks. Admins the owner adds get their own key. Commands to one player (max level,
 * gift, reset locker, kick...) are signed too, so nobody can fake them with a modified mod.
 *
 * Owner only: ban / unban, make admin / remove admin. Owner and admins: everything else.
 */
public final class Admins {
	private Admins() {}

	/** The owner's public key (the private half is in the owner's ~/.squadfall/owner.key). */
	static final String ROOT_PUB = "MCowBQYDK2VwAyEAmZj1XPZRaVMOSwp0r1wFOi6K3lRFegauO+uH7GOk0M8=";

	/** Test builds use their own channel so tests never touch real players. */
	static final String TOPIC_PREFIX = net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment() ? "sqf1/adev/" : "sqf1/a/";
	static final String STATE_TOPIC = TOPIC_PREFIX + "state";
	private static final byte[] STATE_KEY = PartyClient.sha("sqf1-admin-state".getBytes(StandardCharsets.UTF_8));

	public record Entry(UUID id, String name, String pub) {}

	private static volatile long version = -1;
	private static volatile Map<UUID, Entry> admins = Map.of();
	private static volatile Map<UUID, String> bans = Map.of();
	private static boolean loaded;

	// ---------------------------------------------------------------- who's who

	public static boolean banned(UUID u) { load(); return u != null && bans.containsKey(u); }

	public static boolean bannedName(String name) {
		load();
		for (String n : bans.values()) if (n.equalsIgnoreCase(name)) return true;
		return false;
	}

	public static boolean listed(UUID u) { load(); return u != null && admins.containsKey(u); }

	public static List<Entry> adminList() { load(); return new ArrayList<>(admins.values()); }

	public static Map<UUID, String> banList() { load(); return new LinkedHashMap<>(bans); }

	/** The owner, with the owner key on this computer. */
	public static boolean isOwner() { return Admin.isOwnerAccount() && ownerKey() != null; }

	/** Can this computer send admin commands? (owner, or an admin the owner added, with their key here) */
	public static boolean canCommand() {
		if (isOwner()) return true;
		UUID me = PartyClient.myId();
		Entry e = me == null ? null : admins.get(me);
		KeyPair k = e == null ? null : myKey(false);
		return k != null && Base64.getEncoder().encodeToString(k.getPublic().getEncoded()).equals(e.pub());
	}

	// ---------------------------------------------------------------- keys

	private static PrivateKey ownerKey;
	private static boolean ownerKeyChecked;

	private static synchronized PrivateKey ownerKey() {
		if (ownerKeyChecked) return ownerKey;
		ownerKeyChecked = true;
		try {
			Path p = Path.of(System.getProperty("user.home"), ".squadfall", "owner.key");
			if (!Files.exists(p)) return null;
			byte[] der = Base64.getDecoder().decode(Files.readString(p).strip());
			PrivateKey k = KeyFactory.getInstance("Ed25519").generatePrivate(new PKCS8EncodedKeySpec(der));
			// make sure it's really the owner key
			byte[] test = "squadfall".getBytes(StandardCharsets.UTF_8);
			Signature s = Signature.getInstance("Ed25519");
			s.initSign(k);
			s.update(test);
			if (verify(ROOT_PUB, test, s.sign())) ownerKey = k;
		} catch (Exception e) {
			SquadLobbyClient.LOGGER.warn("Could not read the Squadfall owner key", e);
		}
		return ownerKey;
	}

	/** This computer's own admin key (made the first time the owner offers you admin). */
	private static synchronized KeyPair myKey(boolean create) {
		try {
			Path p = LobbyConfig.dir().resolve("admin.key");
			if (Files.exists(p)) {
				String[] f = Files.readString(p).strip().split(":");
				KeyFactory kf = KeyFactory.getInstance("Ed25519");
				return new KeyPair(kf.generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(f[0]))),
					kf.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(f[1]))));
			}
			if (!create) return null;
			KeyPair kp = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
			Files.writeString(p, Base64.getEncoder().encodeToString(kp.getPublic().getEncoded()) + ":" + Base64.getEncoder().encodeToString(kp.getPrivate().getEncoded()));
			return kp;
		} catch (Exception e) {
			SquadLobbyClient.LOGGER.warn("Could not use the admin key", e);
			return null;
		}
	}

	private static boolean verify(String pubB64, byte[] data, byte[] sig) {
		try {
			PublicKey pk = KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(pubB64)));
			Signature s = Signature.getInstance("Ed25519");
			s.initVerify(pk);
			s.update(data);
			return s.verify(sig);
		} catch (Exception e) {
			return false;
		}
	}

	/** Wraps a message in a signed envelope: by the owner key if we have it, else by this computer's admin key. */
	private static JsonObject sign(JsonObject body, boolean ownerOnly) {
		try {
			String text = body.toString();
			PrivateKey k;
			String by;
			if (isOwner()) { k = ownerKey(); by = "root"; }
			else {
				if (ownerOnly) return null;
				KeyPair kp = myKey(false);
				if (kp == null || !canCommand()) return null;
				k = kp.getPrivate();
				by = PartyClient.myId().toString();
			}
			Signature s = Signature.getInstance("Ed25519");
			s.initSign(k);
			s.update(text.getBytes(StandardCharsets.UTF_8));
			JsonObject env = new JsonObject();
			env.addProperty("body", text);
			env.addProperty("sig", Base64.getEncoder().encodeToString(s.sign()));
			env.addProperty("by", by);
			return env;
		} catch (Exception e) {
			SquadLobbyClient.LOGGER.warn("Could not sign an admin message", e);
			return null;
		}
	}

	/** Signs a squad announcement (null if this computer has no admin key). */
	static JsonObject signAnnouncement(String text) {
		if (!canCommand()) return null;
		JsonObject body = new JsonObject();
		body.addProperty("type", "ann");
		body.addProperty("text", text);
		body.addProperty("ts", System.currentTimeMillis());
		return sign(body, false);
	}

	/** Is this chat message really an announcement from an admin (and not an old one sent again)? */
	static boolean isAnnouncement(JsonObject msg, String text) {
		if (!(msg.get("env") instanceof JsonObject env)) return false;
		JsonObject body = open(env, false);
		return body != null && body.has("type") && body.get("type").getAsString().equals("ann") && PartyClient.cleanText(body.get("text").getAsString(), 120).equals(text)
			&& Math.abs(System.currentTimeMillis() - body.get("ts").getAsLong()) < 24 * 3600_000L;
	}

	/** The signed message inside, if the signature is from the owner (or, unless rootOnly, a current admin). */
	private static JsonObject open(JsonObject env, boolean rootOnly) {
		try {
			String text = env.get("body").getAsString(), by = env.get("by").getAsString();
			byte[] sig = Base64.getDecoder().decode(env.get("sig").getAsString());
			String pub;
			if (by.equals("root")) pub = ROOT_PUB;
			else {
				if (rootOnly) return null;
				Entry e = admins.get(UUID.fromString(by));
				if (e == null) return null;
				pub = e.pub();
			}
			if (!verify(pub, text.getBytes(StandardCharsets.UTF_8), sig)) return null;
			JsonObject body = JsonParser.parseString(text).getAsJsonObject();
			body.addProperty("_by", by);
			return body;
		} catch (RuntimeException e) {
			return null;
		}
	}

	// ---------------------------------------------------------------- the shared admin state (admins + bans)

	static synchronized void load() {
		if (loaded) return;
		loaded = true;
		String saved = LobbyConfig.get("adminState", null);
		if (saved != null) try { apply(JsonParser.parseString(saved).getAsJsonObject(), false); } catch (RuntimeException ignored) {}
	}

	static void onMessage(String topic, byte[] payload) {
		if (!topic.equals(STATE_TOPIC) || payload.length == 0) return;
		JsonObject env = PartyClient.open(STATE_KEY, payload);
		if (env != null) apply(env, true);
	}

	/** Applies a signed state if it's newer than the one we have (old ones can't be replayed). */
	private static synchronized void apply(JsonObject env, boolean fresh) {
		JsonObject body = open(env, true);
		if (body == null || !"state".equals(body.get("type").getAsString())) return;
		long v = body.get("v").getAsLong();
		if (v <= version) return;
		Map<UUID, Entry> a = new LinkedHashMap<>();
		for (var e : body.getAsJsonArray("admins")) {
			JsonObject o = e.getAsJsonObject();
			a.put(UUID.fromString(o.get("id").getAsString()), new Entry(UUID.fromString(o.get("id").getAsString()), o.get("name").getAsString(), o.get("pub").getAsString()));
		}
		Map<UUID, String> b = new LinkedHashMap<>();
		for (var e : body.getAsJsonArray("bans")) {
			JsonObject o = e.getAsJsonObject();
			b.put(UUID.fromString(o.get("id").getAsString()), o.get("name").getAsString());
		}
		UUID me = PartyClient.myId();
		boolean wasBanned = me != null && bans.containsKey(me), wasAdmin = me != null && admins.containsKey(me);
		version = v;
		admins = Map.copyOf(a);
		bans = Map.copyOf(b);
		LobbyConfig.set("adminState", env.toString());
		if (fresh && me != null) {
			boolean nowBanned = bans.containsKey(me), nowAdmin = admins.containsKey(me);
			if (nowBanned && !wasBanned) Notify.push(Notify.Kind.ADMIN, "You were banned from Squadfall", "A Squadfall admin turned off squads, friends and messages for you", null, "", "");
			if (!nowBanned && wasBanned) Notify.push(Notify.Kind.ADMIN, "Your Squadfall ban was lifted", "Squads, friends and messages work again", null, "", "");
			if (nowAdmin && !wasAdmin) Notify.push(Notify.Kind.ADMIN, "You're a Squadfall admin now!", "Find the ADMIN button next to your level bar", null, "", "");
			if (!nowAdmin && wasAdmin) Notify.push(Notify.Kind.ADMIN, "You're no longer a Squadfall admin", "", null, "", "");
		}
	}

	/** Owner: publishes a new state. */
	private static synchronized boolean publishState(Map<UUID, Entry> newAdmins, Map<UUID, String> newBans) {
		if (!isOwner()) return false;
		JsonObject body = new JsonObject();
		body.addProperty("type", "state");
		body.addProperty("v", Math.max(version + 1, System.currentTimeMillis()));
		JsonArray a = new JsonArray();
		for (Entry e : newAdmins.values()) {
			JsonObject o = new JsonObject();
			o.addProperty("id", e.id().toString());
			o.addProperty("name", e.name());
			o.addProperty("pub", e.pub());
			a.add(o);
		}
		body.add("admins", a);
		JsonArray b = new JsonArray();
		for (var e : newBans.entrySet()) {
			JsonObject o = new JsonObject();
			o.addProperty("id", e.getKey().toString());
			o.addProperty("name", e.getValue());
			b.add(o);
		}
		body.add("bans", b);
		JsonObject env = sign(body, true);
		if (env == null) return false;
		apply(env, false);
		PartyClient.runAsync(() -> PartyClient.publishRaw(STATE_TOPIC, PartyClient.seal(STATE_KEY, env), true));
		return true;
	}

	/** Owner: ban or unban someone (by name). */
	public static void setBanned(String name, boolean ban, Consumer<String> result) {
		if (!isOwner()) { result.accept("Only the owner can ban"); return; }
		PartyClient.lookupThen(name, u -> Minecraft.getInstance().execute(() -> {
			if (u == null) { result.accept("Couldn't find " + name); return; }
			Map<UUID, String> b = new LinkedHashMap<>(bans);
			if (ban) b.put(u, name); else b.remove(u);
			result.accept(publishState(new LinkedHashMap<>(admins), b) ? (ban ? name + " is banned" : name + " is unbanned") : "Couldn't save the ban list");
		}));
	}

	/** Owner: take someone's admin away. */
	public static void removeAdmin(String name, Consumer<String> result) {
		if (!isOwner()) { result.accept("Only the owner can do that"); return; }
		PartyClient.lookupThen(name, u -> Minecraft.getInstance().execute(() -> {
			Map<UUID, Entry> a = new LinkedHashMap<>(admins);
			if (u == null || a.remove(u) == null) { result.accept(name + " isn't an admin"); return; }
			result.accept(publishState(a, new LinkedHashMap<>(bans)) ? name + " is no longer an admin" : "Couldn't save");
		}));
	}

	// ---------------------------------------------------------------- commands to one player

	/**
	 * Sends a signed command to a player. They get it now if they're online, or the next time they play
	 * (except "kick", which only matters while they're in a game).
	 */
	public static void command(String name, String cmd, JsonObject args, Consumer<String> result) {
		boolean ownerOnly = cmd.equals("adminoffer");
		if (!canCommand() || ownerOnly && !isOwner()) { result.accept(ownerOnly ? "Only the owner can do that" : "This computer has no admin key"); return; }
		PartyClient.lookupThen(name, target -> {
			if (target == null) { Minecraft.getInstance().execute(() -> result.accept("Couldn't find a player called " + name)); return; }
			String nonce = Long.toHexString(new java.security.SecureRandom().nextLong() & Long.MAX_VALUE);
			JsonObject body = args == null ? new JsonObject() : args.deepCopy();
			body.addProperty("type", "cmd");
			body.addProperty("cmd", cmd);
			body.addProperty("to", target.toString());
			body.addProperty("from", PartyClient.myId().toString());
			body.addProperty("fromName", PartyClient.myName());
			body.addProperty("ts", System.currentTimeMillis());
			body.addProperty("nonce", nonce);
			JsonObject env = sign(body, ownerOnly);
			if (env == null) { Minecraft.getInstance().execute(() -> result.accept("Couldn't sign the command")); return; }
			if (ownerOnly) LobbyConfig.set("adminOffer." + nonce, target + ":" + name);
			JsonObject msg = new JsonObject();
			msg.addProperty("type", "acmd");
			msg.addProperty("from", PartyClient.myName());
			msg.add("env", env);
			boolean keep = !cmd.equals("kick");
			PartyClient.toInboxTopic(target, keep ? "/x/" + nonce : "", msg, keep);
			Minecraft.getInstance().execute(() -> result.accept("Sent to " + name + (keep ? " (they get it now, or next time they play)" : "")));
		});
	}

	/** A command for us: check it's really from an admin, do it once, and say it's done. */
	static void onCommand(JsonObject msg, String topic) {
		JsonObject env = msg.getAsJsonObject("env");
		JsonObject body = env == null ? null : open(env, false);
		if (topic.contains("/x/")) PartyClient.publishRaw(topic, new byte[0], true); // done with it: take it off the relay
		if (body == null) return;
		UUID me = PartyClient.myId();
		if (me == null || !body.has("cmd") || !me.toString().equals(body.get("to").getAsString())) return;
		String n = body.get("nonce").getAsString();
		long ts = body.get("ts").getAsLong();
		if (Math.abs(System.currentTimeMillis() - ts) > 30L * 24 * 3600_000) return; // too old
		String seen = LobbyConfig.get("adminNonces", "");
		if (("," + seen + ",").contains("," + n + ",")) return; // already done (no replays)
		String keep = seen.isEmpty() ? n : seen + "," + n;
		if (keep.length() > 3000) keep = keep.substring(keep.indexOf(',', keep.length() - 3000) + 1);
		LobbyConfig.set("adminNonces", keep);
		String cmd = body.get("cmd").getAsString(), who = body.get("fromName").getAsString();
		UUID from = UUID.fromString(body.get("from").getAsString());
		Minecraft.getInstance().execute(() -> {
			String done = run(cmd, body, who, from);
			if (done != null) {
				JsonObject ack = new JsonObject();
				ack.addProperty("type", "aack");
				ack.addProperty("from", PartyClient.myName());
				ack.addProperty("text", done);
				PartyClient.runAsync(() -> PartyClient.toInboxTopic(from, "", ack, false));
			}
		});
	}

	/** Does the command (game thread). Returns what was done, for the admin. */
	private static String run(String cmd, JsonObject b, String who, UUID from) {
		Minecraft mc = Minecraft.getInstance();
		switch (cmd) {
			case "maxlevel" -> {
				int need = (Progression.MAX_LEVEL - 1) * Progression.XP_PER_LEVEL - Progression.xp();
				if (need > 0) Progression.addXp(need);
				Notify.push(Notify.Kind.ADMIN, "Admin " + who + " gave you MAX LEVEL!", "Everything in the pass is unlocked", from, who, "pass");
				return "max level given";
			}
			case "levels" -> {
				int n = Math.max(1, Math.min(99, b.get("amount").getAsInt()));
				Progression.addXp(n * Progression.XP_PER_LEVEL);
				Notify.push(Notify.Kind.ADMIN, "Admin " + who + " gave you " + n + " levels!", "", from, who, "pass");
				return "+" + n + " levels given";
			}
			case "coins" -> {
				int n = Math.max(1, Math.min(1_000_000, b.get("amount").getAsInt()));
				Progression.addCoins(n);
				Notify.push(Notify.Kind.ADMIN, "Admin " + who + " gave you " + n + " coins!", "", from, who, "shop");
				return "+" + n + " coins given";
			}
			case "gift" -> {
				String kind = b.get("kind").getAsString(), id = b.get("id").getAsString();
				Progression.Kind k;
				try { k = Progression.Kind.valueOf(kind); } catch (IllegalArgumentException e) { return null; }
				Gifts.received(k, id, who, from, true);
				return "gift delivered";
			}
			case "resetlook", "resetlocker" -> {
				for (String key : new String[]{"equippedSkin", "equippedModel", "gearHat", "gearBack", "padStyle", "tagStyle", "profileTitle", "profileBanner", "profileFrame", "profileEffect", "profileEmote"})
					LobbyConfig.set(key, null);
				if (cmd.equals("resetlocker")) {
					LobbyConfig.set("owned", null);
					LobbyConfig.set("emoteWheel", null);
					for (int i = 0; i < dev.squadlobby.client.skins.Loadouts.SLOTS; i++) LobbyConfig.set("loadout." + i, null);
				}
				dev.squadlobby.client.skins.SkinLibrary.gearChanged();
				PartyClient.profileChanged();
				Notify.push(Notify.Kind.ADMIN, cmd.equals("resetlocker") ? "Admin " + who + " reset your locker" : "Admin " + who + " reset your look",
					cmd.equals("resetlocker") ? "Shop items were removed; pass items stay" : "Everything is back to the default", from, who, "");
				return cmd.equals("resetlocker") ? "locker reset" : "look reset";
			}
			case "kick" -> {
				if (mc.level == null) return "they weren't in a game";
				mc.disconnectFromWorld(Component.literal("Disconnected by Squadfall admin " + who));
				Notify.push(Notify.Kind.ADMIN, "Disconnected by admin " + who, "A Squadfall admin took you out of your game", from, who, "");
				return "disconnected from their game";
			}
			case "msg" -> {
				String text = b.get("text").getAsString();
				Notify.push(Notify.Kind.ADMIN, "Message from admin " + who, text.length() > 120 ? text.substring(0, 120) : text, from, who, "");
				return "message shown";
			}
			case "adminoffer" -> { // the owner is making us an admin: send back our public key
				if (!"root".equals(b.get("_by").getAsString())) return null;
				KeyPair kp = myKey(true);
				if (kp == null) return null;
				JsonObject reply = new JsonObject();
				reply.addProperty("type", "akey");
				reply.addProperty("from", PartyClient.myName());
				reply.addProperty("uuid", PartyClient.myId().toString());
				reply.addProperty("nonce", b.get("nonce").getAsString());
				reply.addProperty("pub", Base64.getEncoder().encodeToString(kp.getPublic().getEncoded()));
				PartyClient.runAsync(() -> PartyClient.toInboxTopic(from, "/x/" + b.get("nonce").getAsString(), reply, true));
				return null;
			}
			default -> { return null; }
		}
	}

	/** Owner: a player we offered admin sent back their key: add them to the admin list. */
	static void onAdminKey(JsonObject j, String topic) {
		if (topic.contains("/x/")) PartyClient.publishRaw(topic, new byte[0], true);
		if (!isOwner()) return;
		String n = j.get("nonce").getAsString();
		String offer = LobbyConfig.get("adminOffer." + n, null);
		if (offer == null) return;
		String[] f = offer.split(":", 2);
		UUID u = UUID.fromString(f[0]);
		if (!u.toString().equals(j.get("uuid").getAsString())) return;
		LobbyConfig.set("adminOffer." + n, null);
		Minecraft.getInstance().execute(() -> {
			Map<UUID, Entry> a = new LinkedHashMap<>(admins);
			a.put(u, new Entry(u, f[1], j.get("pub").getAsString()));
			if (publishState(a, new LinkedHashMap<>(bans)))
				Notify.push(Notify.Kind.ADMIN, f[1] + " is an admin now", "They can use the admin tools on other players", u, f[1], "");
		});
	}

	/** A player confirmed an admin command. */
	static void onAck(JsonObject j) {
		Notify.toast(Notify.Kind.ADMIN, j.get("from").getAsString() + ": done", j.get("text").getAsString(), PartyClient.uuidOf(j.get("from").getAsString()), null);
	}
}
