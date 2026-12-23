package dev.squadlobby.client.party;

import dev.squadlobby.client.LobbyConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Squadfall's own friends list, saved in the mod's settings. Works on every account and launcher
 * (even when Minecraft's friends feature isn't available), and sits alongside your Minecraft friends.
 */
public final class Friends {
	private Friends() {}

	public static List<String> all() {
		List<String> out = new ArrayList<>();
		for (String s : LobbyConfig.get("squadfallFriends", "").split(",")) if (!s.isBlank()) out.add(s.trim());
		return out;
	}

	public static boolean has(String name) {
		for (String f : all()) if (f.equalsIgnoreCase(name)) return true;
		return false;
	}

	public static void add(String name) {
		if (name == null || name.isBlank() || has(name)) return;
		List<String> list = all();
		list.addFirst(name.trim());
		while (list.size() > 100) list.removeLast();
		LobbyConfig.set("squadfallFriends", String.join(",", list));
	}

	public static void remove(String name) {
		List<String> list = all();
		list.removeIf(n -> n.toLowerCase(Locale.ROOT).equals(name.toLowerCase(Locale.ROOT)));
		LobbyConfig.set("squadfallFriends", String.join(",", list));
		// also forget them from "recent" so they disappear from the list
		List<String> recent = PartyClient.recentPlayers();
		recent.removeIf(n -> n.equalsIgnoreCase(name));
		LobbyConfig.set("recentPlayers", String.join(",", recent));
	}
}
