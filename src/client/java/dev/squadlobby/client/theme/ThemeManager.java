package dev.squadlobby.client.theme;

import dev.squadlobby.client.LobbyConfig;
import dev.squadlobby.client.ui.Theme;

import java.time.LocalDate;

/** Which theme is active: the one you picked, or (AUTO) whatever holiday it is today. */
public final class ThemeManager {
	private ThemeManager() {}

	public static final String AUTO = "AUTO";
	private static HolidayTheme applied;

	/** "AUTO" or a HolidayTheme name. */
	public static String choice() {
		return LobbyConfig.get("theme", AUTO);
	}

	public static void choose(String choice) {
		LobbyConfig.set("theme", choice);
		applyIfChanged();
	}

	public static boolean isAuto() {
		return AUTO.equals(choice());
	}

	public static HolidayTheme current() {
		String c = choice();
		if (!AUTO.equals(c)) {
			try { HolidayTheme t = HolidayTheme.valueOf(c); if (t.unlocked()) return t; } catch (IllegalArgumentException ignored) {}
		}
		return HolidayTheme.forDate(LocalDate.now());
	}

	/** Pushes the theme's colours into the shared UI palette (cheap; call every frame). */
	public static HolidayTheme applyIfChanged() {
		HolidayTheme t = current();
		if (t != applied) {
			applied = t;
			Theme.apply(t);
		}
		return t;
	}
}
