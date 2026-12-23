package dev.squadlobby.client;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SquadLobbyClient implements ClientModInitializer {
	public static final String MOD_ID = "squadlobby";
	public static final Logger LOGGER = LoggerFactory.getLogger("Squadfall");

	/**
	 * "Classic menu" button: the normal main menu (vanilla or your client's, e.g. Lunar's) shows instead of
	 * the lobby until you press "BACK TO SQUADFALL" on it (or restart the game).
	 */
	public static boolean classicMenu = false;

	public static void backToLobby() {
		classicMenu = false;
		net.minecraft.client.Minecraft.getInstance().gui.setScreen(new dev.squadlobby.client.screen.LobbyScreen());
	}

	private static final java.util.Set<String> SEEN_MENUS = java.util.concurrent.ConcurrentHashMap.newKeySet();

	/** Logs each out-of-game menu type once (helps spot other clients' custom main menus). */
	public static void noteMenu(Object screen) {
		Class<?> c = screen.getClass();
		if (SEEN_MENUS.add(c.getName())) {
			StringBuilder chain = new StringBuilder(c.getName());
			for (Class<?> s = c.getSuperclass(); s != null && s != Object.class; s = s.getSuperclass()) chain.append(" < ").append(s.getName());
			LOGGER.info("Menu opened: {}", chain);
		}
	}

	private static int minuteTicks;

	/** Playtime for challenges: minutes in a game, or hanging out in the lobby. */
	private static void countMinutes(net.minecraft.client.Minecraft mc) {
		if (mc.level == null && !(mc.gui.screen() instanceof dev.squadlobby.client.screen.LobbyScreen)) return;
		if (++minuteTicks < 1200) return;
		minuteTicks = 0;
		Progression.event(mc.level != null ? "minute" : "lobbyminute", 1);
		if (mc.level != null) Progression.playMinute(dev.squadlobby.client.party.PartyClient.squadmateHere());
		if (mc.level != null && !mc.isLocalServer()) Progression.serverMinute(dev.squadlobby.client.party.PartyClient.currentServer());
	}

	private static boolean wasInGame;
	private static long gameStart;
	private static String gameWhere = "", gameName = "";
	private static final java.util.Set<String> gameWith = new java.util.LinkedHashSet<>();

	/** Joining a game: XP (and a bonus for the first one each day); a ready you pressed earlier is cleared. */
	private static void watchGameJoin(net.minecraft.client.Minecraft mc) {
		boolean inGame = mc.level != null && mc.player != null;
		if (inGame && !wasInGame) {
			Progression.gameJoined();
			var party = dev.squadlobby.client.party.PartyClient.state();
			if (party.meReady() && System.currentTimeMillis() - dev.squadlobby.client.party.PartyClient.lastDropAt() > 30_000)
				dev.squadlobby.client.party.PartyClient.setReady(false); // you went into a game on your own
			// remember this game for "recent games"
			gameStart = System.currentTimeMillis();
			gameWith.clear();
			gameWhere = "";
			gameName = "";
			try {
				var sp = mc.getSingleplayerServer();
				if (sp != null) {
					String id = String.valueOf(sp.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize().getFileName());
					gameWhere = "world:" + id;
					gameName = id;
					for (var w : dev.squadlobby.client.modes.ServerModes.worlds()) if (w.id().equals(id)) gameName = w.name();
				} else if (mc.getCurrentServer() != null) {
					gameWhere = mc.getCurrentServer().ip;
					gameName = mc.getCurrentServer().name;
				}
			} catch (RuntimeException ignored) {}
		}
		if (inGame && mc.player.tickCount % 200 == 0) { // who from your squad is playing with you
			var party = dev.squadlobby.client.party.PartyClient.state();
			String here = dev.squadlobby.client.party.PartyClient.currentServer();
			for (var m : party.others()) if (!here.isEmpty() && here.equalsIgnoreCase(dev.squadlobby.client.party.PartyClient.serverOf(m.uuid()))) gameWith.add(m.name());
		}
		if (!inGame && wasInGame && !gameWhere.isEmpty()) {
			int minutes = (int) ((System.currentTimeMillis() - gameStart) / 60_000);
			Progression.recordGame(gameWhere, gameName, minutes, String.join(", ", gameWith));
			gameWhere = "";
		}
		wasInGame = inGame;
	}

	private static volatile Object pendingSwapFrom;

	/** Opens the lobby on the next tick if `screen` (another client's main menu) is still showing. */
	public static void swapToLobbyFrom(Object screen) {
		pendingSwapFrom = screen;
	}

	private static void tickSwap(net.minecraft.client.Minecraft mc) {
		Object from = pendingSwapFrom;
		if (from == null) return;
		pendingSwapFrom = null;
		if (mc.level == null && mc.gui.screen() == from) {
			mc.gui.setScreen(new dev.squadlobby.client.screen.LobbyScreen());
		}
	}

	@Override
	public void onInitializeClient() {
		LOGGER.info("Squadfall loaded");
		TickHooks.register(SquadLobbyClient::tickSwap);
		TickHooks.register(dev.squadlobby.client.party.InGame::tick);
		TickHooks.register(SquadLobbyClient::countMinutes);
		TickHooks.register(SquadLobbyClient::watchGameJoin);
		TickHooks.register(dev.squadlobby.client.ui.SquadHud::tick);
		dev.squadlobby.client.party.PartyClient.start((ip, name) -> {
			// the whole squad pressed READY (in the lobby or from inside a game): everyone drops in together
			net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
			boolean inGame = mc.level != null;
			String label = name.isEmpty() ? ip : name;
			if (dev.squadlobby.client.party.PartyClient.isWorldMode(ip)) {
				boolean leads = dev.squadlobby.client.party.PartyClient.state().isLeader();
				String hosting = mc.getSingleplayerServer() == null ? "" : String.valueOf(mc.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize().getFileName());
				String leaderAt = dev.squadlobby.client.party.PartyClient.serverOf(dev.squadlobby.client.party.PartyClient.state().party() == null ? null
					: dev.squadlobby.client.party.PartyClient.state().party().leader());
				if (inGame && (leads ? ip.substring("world:".length()).equals(hosting)
					: !leaderAt.isEmpty() && leaderAt.equalsIgnoreCase(dev.squadlobby.client.party.PartyClient.currentServer()))) {
					dev.squadlobby.client.ui.Notify.toast(dev.squadlobby.client.ui.Notify.Kind.READY, "Squad dropped into " + label, "You're already here!", null, "drop");
					return;
				}
				if (inGame) mc.disconnectFromWorld(net.minecraft.network.chat.Component.literal("Dropping in with your squad"));
				net.minecraft.client.gui.screens.Screen back = inGame ? new dev.squadlobby.client.screen.LobbyScreen() : mc.gui.screen();
				// a singleplayer world: the leader opens it for the squad, everyone else joins them over the home network
				if (dev.squadlobby.client.party.PartyClient.state().isLeader()) {
					dev.squadlobby.client.party.PartyClient.hostWorld();
					dev.squadlobby.client.modes.ServerModes.openWorld(ip.substring("world:".length()), back);
				} else {
					if (inGame) mc.gui.setScreen(back);
					dev.squadlobby.client.party.PartyClient.awaitHost(name.isEmpty() ? "the world" : name);
				}
				return;
			}
			if (inGame && ip.equalsIgnoreCase(dev.squadlobby.client.party.PartyClient.currentServer())) {
				dev.squadlobby.client.ui.Notify.toast(dev.squadlobby.client.ui.Notify.Kind.READY, "Squad dropped into " + label, "You're already here!", null, "drop");
				return;
			}
			dev.squadlobby.client.party.PartyClient.say("Your squad is launching to " + label + "!");
			dev.squadlobby.client.ui.Notify.toast(dev.squadlobby.client.ui.Notify.Kind.READY, "Dropping in!", "Your squad is heading to " + label, null, "drop");
			if (inGame) {
				mc.disconnectFromWorld(net.minecraft.network.chat.Component.literal("Dropping in with your squad"));
				dev.squadlobby.client.modes.ServerModes.connectTo(new dev.squadlobby.client.screen.LobbyScreen(), ip, name);
			} else {
				dev.squadlobby.client.modes.ServerModes.connectTo(mc.gui.screen(), ip, name);
			}
		});
		dev.squadlobby.client.theme.MenuMusic.install();
		DevTour.install();
	}
}
