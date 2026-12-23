package dev.squadlobby.client.modes;

import com.mojang.blaze3d.platform.NativeImage;
import dev.squadlobby.client.LobbyConfig;
import dev.squadlobby.client.SquadLobbyClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.resources.Identifier;
import net.minecraft.server.network.EventLoopGroupHolder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The lobby's "modes" are the servers from the player's Multiplayer list.
 * Each one shows the server's own name, icon (favicon) and MOTD, pinged live.
 */
public final class ServerModes {
	private ServerModes() {}

	public static final class Mode {
		public final ServerData data;
		final Identifier iconId;
		byte[] lastIcon;
		boolean hasIcon;

		Mode(ServerData data) {
			this.data = data;
			// our own texture slot, separate from vanilla's Multiplayer screen (which frees its icons on exit)
			this.iconId = Identifier.fromNamespaceAndPath(SquadLobbyClient.MOD_ID,
				"server_icons/" + Integer.toHexString(data.ip.toLowerCase(java.util.Locale.ROOT).hashCode()));
		}

		/** Server icon texture, or null if the server has none yet. */
		public Identifier iconTexture() {
			return hasIcon ? iconId : null;
		}

		public ServerData.State state() {
			return data.state();
		}
	}

	private static final ServerStatusPinger PINGER = new ServerStatusPinger();
	private static final ExecutorService PING_POOL = Executors.newFixedThreadPool(4, r -> {
		Thread t = new Thread(r, "SquadLobby-Ping");
		t.setDaemon(true);
		return t;
	});
	private static final List<Mode> MODES = new ArrayList<>();
	private static long lastRefresh;

	public static List<Mode> all() {
		return MODES;
	}

	/** Reloads the server list and re-pings everything (at most every 5s). */
	public static void refresh(boolean force) {
		long now = System.currentTimeMillis();
		if (!force && now - lastRefresh < 5000 && !MODES.isEmpty()) return;
		lastRefresh = now;

		Minecraft mc = Minecraft.getInstance();
		ServerList list = new ServerList(mc);
		list.load();
		MODES.clear();
		for (int i = 0; i < list.size(); i++) {
			ServerData data = list.get(i);
			Mode mode = new Mode(data);
			uploadIcon(mode, data.getIconBytes());
			MODES.add(mode);
			ping(mode);
		}
	}

	private static void ping(Mode mode) {
		Minecraft mc = Minecraft.getInstance();
		mode.data.setState(ServerData.State.PINGING);
		mode.data.motd = net.minecraft.network.chat.Component.literal("Checking server...");
		PING_POOL.submit(() -> {
			try {
				PINGER.pingServer(mode.data,
					() -> mc.execute(() -> onPinged(mode)),
					() -> mc.execute(() -> onPinged(mode)),
					EventLoopGroupHolder.remote(mc.options.useNativeTransport()));
			} catch (Exception e) {
				mc.execute(() -> {
					mode.data.setState(ServerData.State.UNREACHABLE);
					mode.data.motd = net.minecraft.network.chat.Component.literal("Can't reach server");
				});
			}
		});
	}

	private static void onPinged(Mode mode) {
		boolean compatible = mode.data.protocol == net.minecraft.SharedConstants.getCurrentVersion().protocolVersion();
		mode.data.setState(compatible ? ServerData.State.SUCCESSFUL : ServerData.State.INCOMPATIBLE);
		uploadIcon(mode, mode.data.getIconBytes());
	}

	private static void uploadIcon(Mode mode, byte[] bytes) {
		if (bytes == null) return;
		if (mode.hasIcon && mode.lastIcon != null && Arrays.equals(mode.lastIcon, bytes)) return;
		mode.lastIcon = bytes;
		try {
			NativeImage img = NativeImage.read(bytes);
			Minecraft.getInstance().getTextureManager().register(mode.iconId,
				new net.minecraft.client.renderer.texture.DynamicTexture(() -> "squadfall server icon", img));
			mode.hasIcon = true;
		} catch (Exception e) {
			SquadLobbyClient.LOGGER.warn("Bad icon for server {}", mode.data.name, e);
		}
	}

	public static void tick() {
		PINGER.tick();
	}

	public static void stopPinging() {
		PINGER.removeAll();
	}

	// ---- selection ----

	public static Mode selected() {
		if (MODES.isEmpty()) return null;
		String ip = LobbyConfig.get("selectedServer", "");
		for (Mode m : MODES) if (m.data.ip.equals(ip)) return m;
		return MODES.getFirst();
	}

	public static void select(Mode mode) {
		LobbyConfig.set("selectedServer", mode.data.ip);
		LobbyConfig.set("selectedServerName", mode.data.name);
	}

	/** Finds a mode in your list by address (to show a squad leader's pick with its icon). */
	public static Mode byIp(String ip) {
		for (Mode m : MODES) if (m.data.ip.equalsIgnoreCase(ip)) return m;
		return null;
	}

	/** Joins a server by address (used when your squad leader launches). */
	public static void connectTo(Screen parent, String ip, String name) {
		Mode known = byIp(ip);
		ServerData data = known != null ? known.data : new ServerData(name.isEmpty() ? ip : name, ip, ServerData.Type.OTHER);
		stopPinging();
		ConnectScreen.startConnecting(parent, Minecraft.getInstance(), ServerAddress.parseString(ip), data, false, null);
	}

	// ---- worlds: your singleplayer worlds can be the mode too ----

	public record World(String id, String name, long lastPlayed, String info) {}

	private static final List<World> WORLDS = new java.util.concurrent.CopyOnWriteArrayList<>();
	private static volatile boolean worldsLoading;

	public static List<World> worlds() { return WORLDS; }
	public static boolean worldsLoading() { return worldsLoading; }

	/** Reads your saves folder in the background. */
	public static void refreshWorlds() {
		if (worldsLoading) return;
		worldsLoading = true;
		Minecraft mc = Minecraft.getInstance();
		try {
			var source = mc.getLevelSource();
			source.loadLevelSummaries(source.findLevelCandidates()).whenComplete((list, err) -> mc.execute(() -> {
				worldsLoading = false;
				if (list == null) return;
				WORLDS.clear();
				List<net.minecraft.world.level.storage.LevelSummary> sorted = new ArrayList<>(list);
				sorted.sort((a, b) -> Long.compare(b.getLastPlayed(), a.getLastPlayed()));
				for (var s : sorted) {
					if (s.isDisabled() || s.isLocked()) continue;
					String info = (s.isHardcore() ? "Hardcore" : capitalize(s.getGameMode().getName())) + (s.hasCommands() ? "  •  cheats" : "");
					WORLDS.add(new World(s.getLevelId(), s.getLevelName(), s.getLastPlayed(), info));
				}
			}));
		} catch (Exception e) {
			worldsLoading = false;
			SquadLobbyClient.LOGGER.warn("Could not list worlds", e);
		}
	}

	private static String capitalize(String s) {
		return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}

	public static boolean isWorld(String ip) { return ip != null && ip.startsWith("world:"); }

	public static void selectWorld(World w) {
		LobbyConfig.set("selectedServer", "world:" + w.id());
		LobbyConfig.set("selectedServerName", w.name());
	}

	/** What's picked in the lobby: a server address, or "world:<folder>" for a singleplayer world ("" = nothing). */
	public static String selectedIp() {
		String ip = LobbyConfig.get("selectedServer", "");
		if (isWorld(ip)) return ip;
		Mode m = selected();
		return m == null ? "" : m.data.ip;
	}

	public static String selectedName() {
		String ip = LobbyConfig.get("selectedServer", "");
		if (isWorld(ip)) return LobbyConfig.get("selectedServerName", ip.substring(6));
		Mode m = selected();
		return m == null ? "" : m.data.name;
	}

	public static boolean hasSelection() { return !selectedIp().isEmpty(); }

	/** Go: connect to the server, or open the world. */
	public static void launch(Screen parent, String ip, String name) {
		if (isWorld(ip)) openWorld(ip.substring("world:".length()), parent);
		else connectTo(parent, ip, name);
	}

	public static void openWorld(String id, Screen parent) {
		Minecraft mc = Minecraft.getInstance();
		stopPinging();
		if (id.isBlank() || id.contains("/") || id.contains("\\") || id.contains("..") || id.contains(":")) { // a world folder's name, never a path
			mc.gui.setScreen(parent);
			return;
		}
		try {
			mc.createWorldOpenFlows().openWorld(id, () -> mc.gui.setScreen(parent));
		} catch (Exception e) {
			SquadLobbyClient.LOGGER.warn("Could not open world {}", id, e);
			mc.gui.setScreen(parent);
		}
	}

	public static void connect(Screen parent, Mode mode) {
		stopPinging();
		Minecraft mc = Minecraft.getInstance();
		ConnectScreen.startConnecting(parent, mc, ServerAddress.parseString(mode.data.ip), mode.data, false, null);
	}
}
