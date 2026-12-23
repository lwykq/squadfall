package dev.squadlobby.client.theme;

import dev.squadlobby.client.LobbyConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;

/**
 * Plays the active theme's song in out-of-game menus. Settings:
 *   musicMode  THEME (default) | MINECRAFT (normal menu music) | OFF
 *   musicVolume 0-100
 */
public final class MenuMusic {
	private MenuMusic() {}

	public enum Mode { THEME, MINECRAFT, OFF }

	private static Songs.Song song;
	private static HolidayTheme songTheme;
	private static int step;
	private static int tickInStep;

	public static void install() {
		dev.squadlobby.client.TickHooks.register(MenuMusic::tick);
	}

	public static Mode mode() {
		try { return Mode.valueOf(LobbyConfig.get("musicMode", "THEME")); } catch (IllegalArgumentException e) { return Mode.THEME; }
	}

	public static void setMode(Mode m) {
		LobbyConfig.set("musicMode", m.name());
	}

	public static int volume() {
		try { return Math.max(0, Math.min(100, Integer.parseInt(LobbyConfig.get("musicVolume", "70")))); } catch (NumberFormatException e) { return 70; }
	}

	public static void setVolume(int v) {
		LobbyConfig.set("musicVolume", Integer.toString(Math.max(0, Math.min(100, v))));
	}

	/** True while Squadfall's theme music should replace Minecraft's menu music. */
	public static boolean replacesVanillaMusic() {
		return Minecraft.getInstance().level == null && mode() != Mode.MINECRAFT;
	}

	public static String nowPlaying() {
		return song == null ? "" : song.title();
	}

	/** Restart from the top (e.g. after switching theme). */
	public static void restart() {
		song = null;
	}

	private static boolean broken;

	private static void tick(Minecraft mc) {
		if (broken) return;
		try {
			tickSafe(mc);
		} catch (RuntimeException e) {
			broken = true; // never let a bad song crash the game
			dev.squadlobby.client.SquadLobbyClient.LOGGER.error("Menu music stopped", e);
		}
	}

	private static void tickSafe(Minecraft mc) {
		if (mc.level != null || mode() != Mode.THEME || mc.gui.overlay() != null) {
			song = null;
			return;
		}
		HolidayTheme theme = ThemeManager.current();
		if (song == null || songTheme != theme) {
			song = Songs.forTheme(theme);
			songTheme = theme;
			step = 0;
			tickInStep = 0;
			playStep(mc);
			return;
		}
		if (++tickInStep >= song.ticksPerStep()) {
			tickInStep = 0;
			step = (step + 1) % (song.length() + 8); // a short breath before looping
			playStep(mc);
		}
	}

	private static void playStep(Minecraft mc) {
		if (step >= song.length()) return;
		float master = volume() / 100f;
		if (master <= 0) return;
		for (Songs.Track t : song.tracks()) {
			if (step >= t.steps().size()) continue;
			for (int note : t.steps().get(step)) {
				mc.getSoundManager().play(SimpleSoundInstance.forUI(t.instrument().sound.value(), t.instrument().pitch(note), t.volume() * master));
			}
		}
	}
}
