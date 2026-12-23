package dev.squadlobby.client.party;

import dev.squadlobby.client.LobbyConfig;
import dev.squadlobby.client.Progression;
import dev.squadlobby.client.Shop;
import dev.squadlobby.client.ui.Notify;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Gifts you receive. The item is yours the moment it arrives; then you open it on the gift screen: right away if
 * you're in the lobby, or as soon as you get back to the lobby if you were playing (it waits, even over a restart).
 */
public final class Gifts {
	private Gifts() {}

	/** A gift waiting to be opened. */
	public record Pending(Progression.Kind kind, String id, String from, UUID fromId, boolean admin, String note) {
		String encode() {
			return kind.name() + "\t" + id + "\t" + from + "\t" + (fromId == null ? "" : fromId) + "\t" + (admin ? "1" : "0") + "\t" + note.replace('\t', ' ').replace('\n', ' ');
		}

		static Pending decode(String s) {
			String[] f = s.split("\t", -1);
			if (f.length < 6) return null;
			try {
				return new Pending(Progression.Kind.valueOf(f[0]), f[1], f[2], f[3].isEmpty() ? null : UUID.fromString(f[3]), "1".equals(f[4]), f[5]);
			} catch (IllegalArgumentException e) {
				return null;
			}
		}

		public String itemName() { return Gifts.name(kind, id); }
	}

	public static synchronized List<Pending> pending() {
		List<Pending> out = new ArrayList<>();
		for (String row : LobbyConfig.get("giftReveal", "").split("\n")) {
			Pending p = row.isBlank() ? null : Pending.decode(row);
			if (p != null) out.add(p);
		}
		return out;
	}

	private static void save(List<Pending> list) {
		StringBuilder sb = new StringBuilder();
		for (Pending p : list) { if (!sb.isEmpty()) sb.append('\n'); sb.append(p.encode()); }
		LobbyConfig.set("giftReveal", sb.isEmpty() ? null : sb.toString());
	}

	/** You opened it: it's off the list. */
	public static synchronized void opened(Pending p) {
		List<Pending> list = pending();
		list.remove(p);
		save(list);
	}

	/** A gift arrived (from a friend, or from an admin). */
	public static void received(Progression.Kind kind, String id, String fromName, UUID fromId, boolean admin) {
		String note = "";
		Shop.Item shopItem = Shop.byKey(kind.name() + ":" + id);
		if (Progression.owns(kind, id)) {
			if (shopItem != null) { // you already had it: its price in coins instead
				Progression.addCoins(shopItem.price());
				note = "You already had it, so you got " + shopItem.price() + " coins";
			} else note = "You already had it";
		} else {
			Progression.grant(kind, id);
		}
		Progression.addStat("giftsReceived", 1);
		synchronized (Gifts.class) {
			List<Pending> list = pending();
			if (list.size() < 50) list.add(new Pending(kind, id, fromName, fromId, admin, note)); // (yours either way: this is just the unwrapping)
			save(list);
		}
		Minecraft mc = Minecraft.getInstance();
		boolean playing = mc.level != null;
		Notify.push(Notify.Kind.SHOP, (admin ? "Admin " : "") + fromName + " sent you a gift!", playing ? "Open it when you're back in the lobby" : name(kind, id), fromId, fromName, "shop");
		dev.squadlobby.client.Sfx.levelUp();
		mc.execute(Gifts::showIfWaiting);
	}

	/** In the lobby with an unopened gift? Open the gift screen. */
	public static void showIfWaiting() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null || pending().isEmpty() || System.currentTimeMillis() < dev.squadlobby.client.screen.GiftRevealScreen.snoozedUntil) return;
		var screen = mc.gui.screen();
		if (screen instanceof dev.squadlobby.client.screen.GiftRevealScreen) return;
		if (screen instanceof dev.squadlobby.client.screen.LobbyScreen || screen instanceof dev.squadlobby.client.screen.ShopScreen
			|| screen instanceof dev.squadlobby.client.screen.LockerScreen || screen instanceof dev.squadlobby.client.screen.SquadHubScreen
			|| screen instanceof dev.squadlobby.client.screen.LevelScreen || screen instanceof dev.squadlobby.client.screen.ProfileScreen)
			mc.gui.setScreen(new dev.squadlobby.client.screen.GiftRevealScreen(screen));
	}

	/** The name of any cosmetic (shop or pass). */
	public static String name(Progression.Kind kind, String id) {
		Shop.Item s = Shop.byKey(kind.name() + ":" + id);
		if (s != null) return s.name();
		for (Progression.Reward r : Progression.rewards()) if (r.kind() == kind && r.id().equals(id)) return r.name();
		return id;
	}
}
