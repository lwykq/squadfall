package dev.squadlobby.client;

import dev.squadlobby.client.Progression.Kind;
import dev.squadlobby.client.ui.Notify;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * The item shop: spend the coins you earn from levels, challenges and playtime on things the free pass
 * doesn't have (outfits, hats, back items, emotes, banners, frames, card effects, titles, colours).
 * Every day 2 featured items and 6 daily deals (25% off) rotate in; everything else is always in ALL ITEMS.
 */
public final class Shop {
	private Shop() {}

	public enum Rarity {
		COMMON("COMMON", 0xFF8FD0A0), RARE("RARE", 0xFF4AA8FF), EPIC("EPIC", 0xFFB06BFF), LEGENDARY("LEGENDARY", 0xFFFFB020);

		public final String label;
		public final int color;

		Rarity(String label, int color) {
			this.label = label;
			this.color = color;
		}
	}

	public record Item(Kind kind, String id, String name, int price, Rarity rarity) {
		public String kindName() { return Progression.kindName(kind); }
		public boolean owned() { return Progression.owns(kind, id); }
		public String key() { return kind.name() + ":" + id; }
	}

	private static List<Item> catalog;

	/** Everything you can buy. */
	public static synchronized List<Item> all() {
		if (catalog != null) return catalog;
		List<Item> out = new ArrayList<>();
		for (var o : dev.squadlobby.client.skins.Outfits.ALL) if (o.shop()) out.add(item(Kind.OUTFIT, o.id(), o.name(), 1200));
		for (var e : dev.squadlobby.client.ui.Emotes.Emote.values())
			if (dev.squadlobby.client.ui.Emotes.unlockLevel(e) >= Progression.SHOP) out.add(item(Kind.EMOTE, e.id, e.label, 500));
		for (var h : dev.squadlobby.client.skins.Gear.HATS) if (h.level() >= Progression.SHOP) out.add(item(Kind.HAT, h.id(), h.name(), h.id().contains("crown") ? 1000 : 600));
		for (var b : dev.squadlobby.client.skins.Gear.BACKS) if (b.level() >= Progression.SHOP) out.add(item(Kind.BACK, b.id(), b.name(), b.id().contains("gold") ? 1000 : 700));
		for (var s : Progression.BANNERS) if (s.level() >= Progression.SHOP) out.add(item(Kind.BANNER, s.id(), s.name(), 350));
		for (var s : Progression.FRAMES) if (s.level() >= Progression.SHOP) out.add(item(Kind.FRAME, s.id(), s.name(), 450));
		for (var s : Progression.EFFECTS) if (s.level() >= Progression.SHOP) out.add(item(Kind.EFFECT, s.id(), s.name(), 500));
		for (var t : Progression.TITLES) if (t.level() >= Progression.SHOP) out.add(item(Kind.TITLE, t.id(), "\"" + t.text() + "\"", 200));
		for (var s : Progression.PADS) if (s.level() >= Progression.SHOP) out.add(item(Kind.PAD, s.id(), s.name(), 250));
		for (var s : Progression.TAGS) if (s.level() >= Progression.SHOP) out.add(item(Kind.TAG, s.id(), s.name(), 250));
		out.sort(Comparator.comparingInt(Item::price).reversed());
		catalog = out;
		return catalog;
	}

	private static Item item(Kind kind, String id, String name, int price) {
		Rarity r = price >= 1000 ? Rarity.LEGENDARY : price >= 500 ? Rarity.EPIC : price >= 300 ? Rarity.RARE : Rarity.COMMON;
		return new Item(kind, id, name, price, r);
	}

	public static Item byKey(String key) {
		for (Item i : all()) if (i.key().equals(key)) return i;
		return null;
	}

	// ---------------------------------------------------------------- today's rotation

	private static long seed() {
		return LocalDate.now().toString().hashCode() * 1_000_003L + Progression.parse(LobbyConfig.get("shopShuffle", "0"));
	}

	/** Today's 2 big featured items (outfits, emotes, hats, back items). */
	public static List<Item> featured() {
		List<Item> big = new ArrayList<>();
		for (Item i : all()) if (i.kind == Kind.OUTFIT || i.kind == Kind.EMOTE || i.kind == Kind.BACK || i.kind == Kind.HAT) big.add(i);
		return pick(big, seed(), 2, List.of());
	}

	/** Today's 6 daily deals (25% off). */
	public static List<Item> daily() {
		return pick(all(), seed() * 31 + 11, 6, featured());
	}

	private static List<Item> pick(List<Item> from, long seed, int n, List<Item> skip) {
		Random r = new Random(seed);
		List<Item> pool = new ArrayList<>(from);
		pool.removeAll(skip);
		List<Item> out = new ArrayList<>();
		for (int i = 0; i < n && !pool.isEmpty(); i++) out.add(pool.remove(r.nextInt(pool.size())));
		return out;
	}

	/** What it costs today: daily deals are 25% off. */
	public static int price(Item i) {
		return daily().contains(i) ? (i.price * 3 / 4) / 10 * 10 : i.price;
	}

	public static boolean onSale(Item i) { return daily().contains(i); }

	/** Time until the shop changes (local midnight). */
	public static String refreshesIn() {
		Duration d = Duration.between(LocalDateTime.now(), LocalDate.now().plusDays(1).atStartOfDay());
		long h = d.toHours(), m = d.toMinutesPart();
		return h > 0 ? h + "h " + m + "m" : m + "m";
	}

	/** Admin: roll a new set of shop items right now. */
	public static void shuffle() {
		LobbyConfig.set("shopShuffle", Integer.toString(Progression.parse(LobbyConfig.get("shopShuffle", "0")) + 1));
	}

	// ---------------------------------------------------------------- buying

	public enum Result { BOUGHT, OWNED, TOO_POOR }

	public static synchronized Result buy(Item i) {
		if (i.owned()) return Result.OWNED;
		int cost = price(i);
		if (!Progression.spend(cost)) return Result.TOO_POOR;
		Progression.grant(i.kind, i.id);
		Progression.addStat("bought", 1);
		Notify.push(Notify.Kind.SHOP, "Purchased " + i.name, i.kindName() + " for " + cost + " coins. Find it in your " + where(i.kind) + ".", null, "", "shop");
		Sfx.levelUp();
		dev.squadlobby.client.party.PartyClient.profileChanged();
		return Result.BOUGHT;
	}

	/** Puts on something you own (any cosmetic). Returns a short message. */
	public static String equip(Kind kind, String id) {
		switch (kind) {
			case OUTFIT -> {
				var e = dev.squadlobby.client.skins.SkinLibrary.byKey("outfit:" + id);
				if (e == null) return "Couldn't find that outfit";
				LobbyConfig.set("equippedSkin", e.key);
				LobbyConfig.set("equippedModel", e.defaultModel() == net.minecraft.world.entity.player.PlayerModelType.SLIM ? "slim" : "wide");
				dev.squadlobby.client.skins.SkinLibrary.gearChanged();
				var share = dev.squadlobby.client.skins.SkinLibrary.currentForSquad();
				if (share != null) {
					dev.squadlobby.client.party.PartyClient.shareSkin(share.png(), share.slim());
					dev.squadlobby.client.skins.SkinUploader.upload(share.png(), share.slim()); // so everyone in game sees it too
				}
				Progression.event("skin", 1);
			}
			case HAT, BACK -> {
				dev.squadlobby.client.skins.Gear.equip(dev.squadlobby.client.skins.Gear.byId(id), true);
				dev.squadlobby.client.skins.SkinLibrary.gearChanged();
				Progression.event("gear", 1);
			}
			case EMOTE -> dev.squadlobby.client.party.PartyClient.emote(id);
			case BANNER -> Progression.chooseBanner(Progression.byId(Progression.BANNERS, id));
			case FRAME -> Progression.chooseFrame(Progression.byId(Progression.FRAMES, id));
			case EFFECT -> Progression.chooseEffect(Progression.byId(Progression.EFFECTS, id));
			case TITLE -> Progression.chooseTitle(Progression.titleById(id));
			case PAD -> Progression.choose(true, Progression.byId(Progression.PADS, id));
			case TAG -> Progression.choose(false, Progression.byId(Progression.TAGS, id));
			case THEME -> dev.squadlobby.client.theme.ThemeManager.choose(id);
		}
		dev.squadlobby.client.party.PartyClient.profileChanged();
		return kind == Kind.EMOTE ? "Add it to your emote wheel in Locker > EMOTES" : "Equipped!";
	}

	/** Where to equip something you bought. */
	public static String where(Kind kind) {
		return switch (kind) {
			case OUTFIT -> "Locker";
			case HAT, BACK -> "Locker > HATS & BACK";
			case EMOTE -> "Locker > EMOTES";
			case PAD, TAG, TITLE, BANNER, FRAME, EFFECT -> "Profile";
			case THEME -> "Theme menu";
		};
	}
}
