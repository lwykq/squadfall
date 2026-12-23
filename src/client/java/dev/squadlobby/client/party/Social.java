package dev.squadlobby.client.party;

import dev.squadlobby.client.LobbyConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Who you've muted or blocked, and what Squadfall may show you while you're in a game.
 *  - Muted: their squad chat, reactions and private messages don't pop up or play sounds (messages are still saved).
 *  - Blocked: everything from them is ignored (messages, invites, join requests), and if you lead a squad
 *    they can't stay in it.
 */
public final class Social {
	private Social() {}

	private static List<String> list(String key) {
		List<String> out = new ArrayList<>();
		for (String s : LobbyConfig.get(key, "").split(",")) if (!s.isBlank()) out.add(s.trim());
		return out;
	}

	private static boolean in(String key, String name) {
		if (name == null) return false;
		for (String s : list(key)) if (s.equalsIgnoreCase(name)) return true;
		return false;
	}

	private static void set(String key, String name, boolean on) {
		List<String> l = list(key);
		l.removeIf(n -> n.equalsIgnoreCase(name));
		if (on) l.addFirst(name.trim());
		LobbyConfig.set(key, String.join(",", l));
	}

	public static boolean muted(String name) { return in("mutedPlayers", name) || blocked(name); }
	public static boolean blocked(String name) { return in("blockedPlayers", name); }
	public static void setMuted(String name, boolean on) { set("mutedPlayers", name, on); }

	public static void setBlocked(String name, boolean on) {
		set("blockedPlayers", name, on);
		if (on) PartyClient.onBlocked(name);
	}

	public static List<String> blockedList() { return list("blockedPlayers"); }
	public static List<String> mutedList() { return list("mutedPlayers"); }

	// ---- what shows up in your chat while you're in a game ----

	public enum InGameMessages { ALL, FRIENDS, OFF }

	public static InGameMessages inGameMessages() {
		try { return InGameMessages.valueOf(LobbyConfig.get("igMessages", "ALL").toUpperCase(Locale.ROOT)); } catch (IllegalArgumentException e) { return InGameMessages.ALL; }
	}

	public static void cycleInGameMessages() {
		InGameMessages[] v = InGameMessages.values();
		LobbyConfig.set("igMessages", v[(inGameMessages().ordinal() + 1) % v.length].name());
	}

	public static String inGameMessagesLabel() {
		return switch (inGameMessages()) {
			case ALL -> "Messages in game: ALL";
			case FRIENDS -> "Messages in game: FRIENDS";
			case OFF -> "Messages in game: OFF";
		};
	}

	public static boolean inGameSquadChat() { return !"0".equals(LobbyConfig.get("igSquadChat", "1")); }
	public static void toggleInGameSquadChat() { LobbyConfig.set("igSquadChat", inGameSquadChat() ? "0" : "1"); }

	public static boolean inGameInvites() { return !"0".equals(LobbyConfig.get("igInvites", "1")); }
	public static void toggleInGameInvites() { LobbyConfig.set("igInvites", inGameInvites() ? "0" : "1"); }

	public static boolean isFriend(String name) {
		if (Friends.has(name)) return true;
		try {
			for (var f : net.minecraft.client.Minecraft.getInstance().getPlayerSocialManager().getFriends()) if (f.name().equalsIgnoreCase(name)) return true;
		} catch (Throwable ignored) {}
		return false;
	}

	/** Everyone you know: Minecraft friends, Squadfall friends, recent squadmates, people you message (not you, not blocked). */
	public static java.util.List<String> people() {
		java.util.Map<String, String> ordered = new java.util.LinkedHashMap<>();
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		try {
			for (var f : mc.getPlayerSocialManager().getFriends()) {
				ordered.put(f.name().toLowerCase(java.util.Locale.ROOT), f.name());
				PartyClient.rememberPlayer(f.name(), f.id());
			}
		} catch (Throwable ignored) {
			// friends unavailable (offline account)
		}
		for (String r : Friends.all()) ordered.putIfAbsent(r.toLowerCase(java.util.Locale.ROOT), r);
		for (String r : PartyClient.recentPlayers()) ordered.putIfAbsent(r.toLowerCase(java.util.Locale.ROOT), r);
		for (String r : PartyClient.conversationPartners()) ordered.putIfAbsent(r.toLowerCase(java.util.Locale.ROOT), r);
		ordered.remove(mc.getUser().getName().toLowerCase(java.util.Locale.ROOT));
		java.util.List<String> out = new java.util.ArrayList<>(ordered.values());
		out.removeIf(Social::blocked);
		return out;
	}
}