package dev.squadlobby.client.compat;

import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/** How a server check went. Newer Minecraft versions keep this in ServerData; here it's worked out from the ping. */
public enum ServerState {
	INITIAL, PINGING, UNREACHABLE, INCOMPATIBLE, SUCCESSFUL;

	private static final Map<ServerData, ServerState> STATES = Collections.synchronizedMap(new WeakHashMap<>());

	public static void set(ServerData data, ServerState state) {
		if (state == PINGING) data.ping = -1;
		STATES.put(data, state);
	}

	public static ServerState of(ServerData data) {
		ServerState s = STATES.getOrDefault(data, INITIAL);
		if (s != PINGING) return s;
		if (data.ping >= 0) return data.protocol == SharedConstants.getCurrentVersion().getProtocolVersion() ? SUCCESSFUL : INCOMPATIBLE;
		if (data.motd != null && data.motd.getContents() instanceof TranslatableContents t && t.getKey().startsWith("multiplayer.status.cannot")) return UNREACHABLE;
		return PINGING;
	}
}
