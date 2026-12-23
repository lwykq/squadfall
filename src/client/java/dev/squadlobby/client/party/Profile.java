package dev.squadlobby.client.party;

import com.google.gson.JsonObject;
import dev.squadlobby.client.LobbyConfig;
import dev.squadlobby.client.Progression;

/**
 * Your Squadfall profile: bio, title, banner and what you share with friends (current server, most played
 * server, level, online status). Friends see it on your profile card. Anything you switch off isn't sent at all.
 */
public final class Profile {
	private Profile() {}

	/** What a friend's profile card shows. Fields they chose to hide are empty / -1. */
	public record Card(String name, boolean online, boolean inGame, boolean afk, String where, String server, boolean lan,
	                   String mostPlayed, int level, String title, String banner, String tag, String bio, int hours,
	                   String frame, String effect, String badges, String emote, int games, boolean admin, String squad, int squadOpen) {
		public static Card offline(String name) {
			return new Card(name, false, false, false, "Offline", "", false, "", -1, "", "night", "white", "", -1, "none", "none", "", "", -1, false, "", 0);
		}

		/** Their squad is public and has room: you can just join. */
		public boolean canJoinSquad() { return online && !squad.isEmpty() && squadOpen > 0; }

		/** Badge ids, best first. */
		public java.util.List<String> badgeList() {
			java.util.List<String> out = new java.util.ArrayList<>();
			for (String b : badges.split(",")) if (!b.isBlank()) out.add(b.trim());
			return out;
		}
	}

	public static String bio() { return LobbyConfig.get("profileBio", ""); }

	public static void setBio(String bio) {
		String b = bio == null ? "" : bio.strip();
		if (b.length() > 60) b = b.substring(0, 60);
		LobbyConfig.set("profileBio", b.isEmpty() ? null : b);
		Progression.event("profile", 1);
	}

	public static boolean showServer() { return flag("shareServer"); }
	public static boolean showMostPlayed() { return flag("shareTopServer"); }
	public static boolean showLevel() { return flag("shareLevel"); }
	public static boolean showOnline() { return flag("shareOnline"); }

	public static void toggle(String key) { LobbyConfig.set(key, flag(key) ? "0" : "1"); }

	public static boolean flag(String key) { return !"0".equals(LobbyConfig.get(key, "1")); }

	/** Your card as friends will see it (respecting your privacy switches). */
	public static Card mine(String name, String where, String server, boolean lan, boolean inGame, boolean afk, String squad, int squadOpen) {
		return new Card(name, true, inGame, afk, where, showServer() ? server : "", lan,
			showMostPlayed() ? Progression.mostPlayedServer() : "",
			showLevel() ? Progression.level() : -1,
			Progression.titleById(Progression.titleId()).text(), Progression.bannerId(), Progression.tagId(), bio(),
			Progression.stat("minutes") / 60, Progression.frameId(), Progression.effectId(), myBadges(), Progression.favEmote(),
			Progression.stat("games"), dev.squadlobby.client.Admin.broadcast(), squad, squadOpen);
	}

	private static String myBadges() {
		StringBuilder sb = new StringBuilder();
		for (Progression.Badge b : Progression.badges()) { if (!sb.isEmpty()) sb.append(','); sb.append(b.id()); }
		return sb.toString();
	}

	static JsonObject toJson(Card c) {
		JsonObject j = new JsonObject();
		j.addProperty("ts", System.currentTimeMillis());
		j.addProperty("where", c.where());
		j.addProperty("game", c.inGame());
		j.addProperty("afk", c.afk());
		if (!c.server().isEmpty()) j.addProperty("srv", c.server());
		if (c.lan()) j.addProperty("lan", true);
		if (!c.mostPlayed().isEmpty()) j.addProperty("top", c.mostPlayed());
		j.addProperty("lvl", c.level());
		j.addProperty("title", c.title());
		j.addProperty("banner", c.banner());
		j.addProperty("tag", c.tag());
		if (!c.bio().isEmpty()) j.addProperty("bio", c.bio());
		j.addProperty("hours", c.hours());
		j.addProperty("frame", c.frame());
		j.addProperty("fx", c.effect());
		if (!c.badges().isEmpty()) j.addProperty("badges", c.badges());
		if (!c.emote().isEmpty()) j.addProperty("emote", c.emote());
		j.addProperty("games", c.games());
		if (c.admin()) j.addProperty("adm", true);
		if (!c.squad().isEmpty()) { j.addProperty("sq", c.squad()); j.addProperty("sqo", c.squadOpen()); }
		return j;
	}

	static Card fromJson(String name, JsonObject j) {
		return new Card(name, true,
			j.has("game") && j.get("game").getAsBoolean(),
			j.has("afk") && j.get("afk").getAsBoolean(),
			str(j, "where", "Online"), str(j, "srv", ""), j.has("lan") && j.get("lan").getAsBoolean(), str(j, "top", ""),
			j.has("lvl") ? j.get("lvl").getAsInt() : -1, str(j, "title", ""), str(j, "banner", "night"), str(j, "tag", "white"),
			str(j, "bio", ""), j.has("hours") ? j.get("hours").getAsInt() : -1,
			str(j, "frame", "none"), str(j, "fx", "none"), str(j, "badges", ""), str(j, "emote", ""),
			j.has("games") ? j.get("games").getAsInt() : -1,
			j.has("adm") && j.get("adm").getAsBoolean() && dev.squadlobby.client.Admin.isAdmin(name, PartyClient.uuidOf(name)),
			str(j, "sq", ""), j.has("sqo") ? j.get("sqo").getAsInt() : 0);
	}

	private static String str(JsonObject j, String k, String def) {
		try { return j.has(k) ? j.get(k).getAsString() : def; } catch (RuntimeException e) { return def; }
	}
}
