package dev.squadlobby.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Recognises "the main menu" on every client, so the lobby can take its place.
 *
 *  - Vanilla / Fabric / Prism / Modrinth / most modpacks: TitleScreen.
 *  - Lunar Client: own main menu with a scrambled class name that changes each update, drawn
 *    with a web overlay. The first Lunar screen opened outside a world is learned as its menu.
 *  - OneClient (Polyfrost): OneClientMenuScreen.
 *  - Anything plainly named like a main/title menu.
 *  - Any other client (Feather, ...): menus that appear where the main menu would get a small
 *    "Squadfall Lobby" button (see ScreenFallbackMixin). Clicking it teaches us that class, which
 *    is saved, so from then on that menu is replaced automatically.
 */
public final class MainMenuDetector {
	private MainMenuDetector() {}

	private static final String[] LEARN_FIRST_IN_PACKAGE = {"com.moonsworth.lunar."};
	private static final Set<String> KNOWN_MENUS = Set.of(
		"org.polyfrost.oneclient.gui.OneClientMenuScreen"
	);
	/** Mod libraries whose screens are never main menus (config screens, popups, ...). */
	private static final String[] NEVER_MENU_PACKAGES = {
		"net.minecraft.", "dev.squadlobby.", "com.terraformersmc.modmenu.", "me.shedaniel.", "dev.isxander.yacl",
		"gg.essential.", "net.fabricmc.", "org.polyfrost.oneconfig.", "fi.dy.masa."
	};

	private static volatile Class<?> learnedThisSession;
	private static final Set<String> savedMenus = Collections.synchronizedSet(new LinkedHashSet<>());
	private static boolean savedLoaded;
	/** Screens that opened where a main menu would appear (title contexts) but that we don't recognise. */
	private static final Map<Screen, Boolean> candidates = Collections.synchronizedMap(new WeakHashMap<>());

	// ---------------------------------------------------------------- recognition

	public static boolean isMainMenu(Screen screen) {
		if (screen instanceof TitleScreen) return true;
		Class<?> c = screen.getClass();
		String name = c.getName();
		if (c == learnedThisSession || KNOWN_MENUS.contains(name) || saved().contains(name)) return true;
		if (isLibraryScreen(name)) return false;

		if (learnedThisSession == null) {
			for (String pkg : LEARN_FIRST_IN_PACKAGE) {
				if (name.startsWith(pkg)) {
					learnedThisSession = c;
					SquadLobbyClient.LOGGER.info("Using the lobby in place of this client's main menu ({})", name);
					return true;
				}
			}
		}
		String simple = c.getSimpleName().toLowerCase(Locale.ROOT);
		return simple.contains("titlescreen") || simple.contains("mainmenu") || simple.equals("menuscreen");
	}

	/**
	 * A main menu that belongs to another client rather than vanilla's TitleScreen.
	 * These are opened first and swapped for the lobby a tick later, so clients that draw their
	 * menu as an overlay (Lunar) see the screen change and hide the overlay.
	 */
	public static boolean isClientMenu(Screen screen) {
		return !(screen instanceof TitleScreen) && isMainMenu(screen);
	}

	static boolean isLibraryScreen(String className) {
		for (String p : NEVER_MENU_PACKAGES) if (className.startsWith(p)) return true;
		return false;
	}

	// ---------------------------------------------------------------- unknown clients: learn by click

	/** Called for every screen opened outside a world, with whatever was showing before it. */
	public static void noteOpened(Screen screen, Screen previous) {
		if (screen == null || isLibraryScreen(screen.getClass().getName()) || isMainMenu(screen)) return;
		boolean titleContext = previous == null
			|| previous instanceof GenericMessageScreen
			|| previous instanceof DisconnectedScreen
			|| previous instanceof ConnectScreen
			|| previous.getClass().getName().startsWith("net.minecraft.client.gui.screens.LevelLoading")
			|| previous.getClass().getName().startsWith("net.minecraft.client.gui.screens.Progress");
		if (titleContext) candidates.put(screen, Boolean.TRUE);
	}

	/** Should this screen get the "Squadfall Lobby" fallback button? */
	public static boolean wantsFallbackButton(Screen screen) {
		return Minecraft.getInstance().level == null && candidates.containsKey(screen);
	}

	/** Player clicked the fallback button: remember this menu class for good. */
	public static void learn(Screen screen) {
		String name = screen.getClass().getName();
		saved().add(name);
		LobbyConfig.set("mainMenuClasses", String.join(",", saved()));
		SquadLobbyClient.LOGGER.info("Learned main menu class {}", name);
	}

	private static Set<String> saved() {
		if (!savedLoaded) {
			savedLoaded = true;
			for (String s : LobbyConfig.get("mainMenuClasses", "").split(",")) if (!s.isBlank()) savedMenus.add(s.trim());
		}
		return savedMenus;
	}

	// ---------------------------------------------------------------- Lunar's overlay

	/** True when Lunar Client is the launcher (its main menu was replaced this session). */
	public static boolean onLunar() {
		Class<?> c = learnedThisSession;
		return c != null && c.getName().startsWith("com.moonsworth.lunar.");
	}

	/**
	 * Space (in GUI pixels) to keep clear at the {top, bottom} of the lobby. Once we've left Lunar's
	 * menu its top overlay is gone, but it still prints its version text and logo along the bottom.
	 */
	public static int[] overlayInsets() {
		if (!onLunar()) return new int[]{0, 0};
		double scale = Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
		return new int[]{0, (int) Math.ceil(50 / scale)};
	}
}
