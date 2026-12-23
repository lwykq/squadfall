package dev.squadlobby.client.ui;

import dev.squadlobby.client.LobbyConfig;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * Squadfall notifications: pop-ups in the top-right corner (lobby and in game) plus an inbox you can
 * open from the Squadfall menu (ALERTS) with a button for each one: REPLY, JOIN, LET IN, OPEN...
 */
public final class Notify {
	private Notify() {}

	public enum Kind {
		MESSAGE("✉", 0xFFFF8AD8, 6500),
		INVITE("+", 0xFF5CF0B0, 10000),
		REQUEST("?", 0xFF5CF0B0, 10000),
		FRIEND("●", 0xFF7CD4FF, 4500),
		SQUAD("♛", 0xFF8FE8FF, 4500),
		READY("✔", 0xFF5CF0B0, 6000),
		LEVEL("★", 0xFFFFD54A, 8000),
		REWARD("+", 0xFFFFD54A, 5500),
		SHOP("◆", 0xFFFFA34A, 5500),
		ADMIN("!", 0xFFFF4D6D, 7000),
		INFO("i", 0xFFB4AFD6, 4500);

		public final String icon;
		public final int color;
		public final long showMs;

		Kind(String icon, int color, long showMs) {
			this.icon = icon;
			this.color = color;
			this.showMs = showMs;
		}
	}

	/** One notification. who = the player it's about (for REPLY / JOIN buttons), data = invite code etc. */
	public record Alert(long id, Kind kind, String title, String text, UUID face, long time, String who, String data) {}

	private static final Deque<Alert> ALERTS = new ConcurrentLinkedDeque<>();
	private static volatile int unread, version;
	private static long nextId = 1;

	// ---------------------------------------------------------------- settings

	public enum Style { POPUPS, CHAT, BOTH }

	/** How Squadfall tells you things while you play: pop-ups, lines in your chat, or both. */
	public static Style style() {
		try { return Style.valueOf(LobbyConfig.get("alertStyle", "POPUPS")); } catch (IllegalArgumentException e) { return Style.POPUPS; }
	}

	public static void cycleStyle() {
		Style[] all = Style.values();
		LobbyConfig.set("alertStyle", all[(style().ordinal() + 1) % all.length].name());
	}

	public static String styleLabel() {
		return switch (style()) {
			case POPUPS -> "Alerts: POP-UPS";
			case CHAT -> "Alerts: IN CHAT";
			case BOTH -> "Alerts: POP-UPS + CHAT";
		};
	}

	/** Do not disturb: no pop-ups at all (everything still goes to your inbox). */
	public static boolean dnd() { return "1".equals(LobbyConfig.get("dnd", "0")); }
	public static void toggleDnd() { LobbyConfig.set("dnd", dnd() ? "0" : "1"); }

	public static boolean popups() { return !dnd() && style() != Style.CHAT; }
	public static boolean chatLines() { return style() != Style.POPUPS; }

	// ---------------------------------------------------------------- inbox

	public static List<Alert> all() { return new ArrayList<>(ALERTS); }
	public static int unread() { return unread; }
	public static int version() { return version; }

	public static void markAllRead() {
		if (unread != 0) { unread = 0; version++; }
	}

	public static void clear() {
		ALERTS.clear();
		unread = 0;
		version++;
	}

	public static void remove(Alert a) {
		ALERTS.remove(a);
		version++;
	}

	// ---------------------------------------------------------------- pushing

	/** A notification: saved to the inbox and shown as a pop-up. */
	public static void push(Kind kind, String title, String text, UUID face, String who, String data) {
		push(kind, title, text, face, who, data, null, true);
	}

	/**
	 * @param token pop-ups with the same token replace each other (e.g. squad chat), null = always a new one
	 * @param keep  false = pop-up only, not kept in the inbox (small things like "+150 XP")
	 */
	public static synchronized void push(Kind kind, String title, String text, UUID face, String who, String data, Object token, boolean keep) {
		if (keep) {
			ALERTS.addFirst(new Alert(nextId++, kind, title, text == null ? "" : text, face, System.currentTimeMillis(), who == null ? "" : who, data == null ? "" : data));
			while (ALERTS.size() > 60) ALERTS.pollLast();
			unread++;
			version++;
		}
		if (popups()) toast(kind, title, text, face, token);
	}

	/** Just the pop-up (nothing in the inbox). */
	public static void toast(Kind kind, String title, String text, UUID face, Object token) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || dnd()) return;
		mc.execute(() -> {
			try {
				var tm = mc.gui.toastManager();
				Object tk = token == null ? new Object() : token;
				SquadToast existing = token == null ? null : tm.getToast(SquadToast.class, tk);
				if (existing != null) existing.set(kind, title, text, face);
				else tm.addToast(new SquadToast(tk, kind, title, text, face));
			} catch (RuntimeException e) {
				dev.squadlobby.client.SquadLobbyClient.LOGGER.debug("toast failed", e);
			}
		});
	}

	public static boolean inGame() {
		Minecraft mc = Minecraft.getInstance();
		return mc != null && mc.level != null;
	}
}
