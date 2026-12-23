package dev.squadlobby.client;

import net.minecraft.client.Minecraft;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * End-of-tick callbacks. Squadfall uses its own tiny hook (see MinecraftTickMixin) instead of
 * Fabric API, so the mod runs on any Fabric setup, including clients/modpacks without Fabric API.
 */
public final class TickHooks {
	private TickHooks() {}

	private static final List<Consumer<Minecraft>> HOOKS = new CopyOnWriteArrayList<>();

	public static void register(Consumer<Minecraft> hook) {
		HOOKS.add(hook);
	}

	public static void run(Minecraft mc) {
		for (Consumer<Minecraft> h : HOOKS) {
			try {
				h.accept(mc);
			} catch (RuntimeException e) {
				SquadLobbyClient.LOGGER.error("Squadfall tick hook failed", e);
			}
		}
	}
}
