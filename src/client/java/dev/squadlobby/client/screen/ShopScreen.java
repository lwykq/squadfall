package dev.squadlobby.client.screen;

import dev.squadlobby.client.LobbyConfig;
import dev.squadlobby.client.Progression;
import dev.squadlobby.client.Progression.Kind;
import dev.squadlobby.client.Shop;
import dev.squadlobby.client.party.PartyClient;
import dev.squadlobby.client.skins.Gear;
import dev.squadlobby.client.skins.SkinFetcher;
import dev.squadlobby.client.skins.SkinLibrary;
import dev.squadlobby.client.ui.LobbyAvatar;
import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.ProfileArt;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.ArrayList;
import java.util.List;

/**
 * The item shop. TODAY: 2 featured items and 6 daily deals (25% off), new every day. ALL ITEMS: everything,
 * by category. Click an item to see it on your character, then BUY (and confirm) with your coins.
 */
public class ShopScreen extends Screen {
	private enum Page { TODAY, ALL }
	private enum Filter { ALL("ALL"), OUTFITS("OUTFITS"), EMOTES("EMOTES"), GEAR("HATS & BACK"), PROFILE("PROFILE"), COLOURS("COLOURS");
		final String label;
		Filter(String label) { this.label = label; }
		boolean has(Kind k) {
			return switch (this) {
				case ALL -> true;
				case OUTFITS -> k == Kind.OUTFIT;
				case EMOTES -> k == Kind.EMOTE;
				case GEAR -> k == Kind.HAT || k == Kind.BACK;
				case PROFILE -> k == Kind.BANNER || k == Kind.FRAME || k == Kind.EFFECT || k == Kind.TITLE;
				case COLOURS -> k == Kind.PAD || k == Kind.TAG;
			};
		}
	}

	private static Page page = Page.TODAY;
	private static Filter filter = Filter.ALL;
	private static int allPage;

	private final Screen parent;
	private final List<LobbyButton> tiles = new ArrayList<>();
	private final List<Shop.Item> tileItems = new ArrayList<>();
	private final List<Boolean> tileBig = new ArrayList<>();
	private Shop.Item selected;
	private long selectedAt;
	private boolean confirming;
	private String status = "";
	private int statusColor = Theme.TEXT_DIM;
	private int tickCount;
	private LobbyAvatar preview;
	private int featuredLabelY, dailyLabelY;

	public ShopScreen(Screen parent) {
		super(Component.literal("Item Shop"));
		this.parent = parent;
		Progression.event("shopvisit", 1);
	}

	private int panelW() { return Math.min(150, width / 3); }
	private int panelX() { return width - panelW() - 12; }
	private int gridX() { return 12; }
	private int gridW() { return panelX() - 12 - gridX(); }

	@Override
	protected void init() {
		tiles.clear();
		tileItems.clear();
		tileBig.clear();
		if (selected == null) selected = Shop.featured().isEmpty() ? null : Shop.featured().getFirst();

		// tabs
		int tx = 12;
		tx += tab(tx, 32, "TODAY", page == Page.TODAY, () -> page = Page.TODAY);
		tab(tx, 32, "ALL ITEMS", page == Page.ALL, () -> page = Page.ALL);
		int y0 = 48;
		if (page == Page.ALL) { // categories (wrap onto a second row on small screens)
			int fx = 12, fy = 47;
			for (Filter f : Filter.values()) {
				int w = font.width(f.label) + 8;
				if (fx + w > gridX() + gridW()) { fx = 12; fy += 15; }
				addRenderableWidget(new LobbyButton(fx, fy, w, 13, Component.literal(f.label), LobbyButton.Style.PANEL, b -> { filter = f; allPage = 0; rebuildWidgets(); })
					.selected(filter == f).textScale(1f));
				fx += w + 2;
			}
			y0 = fy + 17;
		}

		int bottom = height - 30;
		if (page == Page.TODAY) {
			int avail = bottom - y0 - 22;
			int fh = Math.max(44, (int) (avail * 0.42f));
			int dh = Math.max(30, (avail - fh - 6) / 2 - 2);
			featuredLabelY = y0;
			List<Shop.Item> feat = Shop.featured();
			int fw = (gridW() - 6) / Math.max(1, feat.size());
			for (int i = 0; i < feat.size(); i++) tile(gridX() + i * (fw + 6), y0 + 11, fw, fh, feat.get(i), true);
			dailyLabelY = y0 + 11 + fh + 5;
			List<Shop.Item> daily = Shop.daily();
			int dw = (gridW() - 2 * 5) / 3;
			for (int i = 0; i < daily.size(); i++) tile(gridX() + (i % 3) * (dw + 5), dailyLabelY + 11 + (i / 3) * (dh + 4), dw, dh, daily.get(i), false);
		} else {
			List<Shop.Item> items = new ArrayList<>();
			for (Shop.Item i : Shop.all()) if (filter.has(i.kind())) items.add(i);
			int tw = 64, th = 52, gap = 5;
			int cols = Math.max(1, (gridW() + gap) / (tw + gap));
			tw = (gridW() - (cols - 1) * gap) / cols;
			int rows = Math.max(1, (bottom - y0 - 4 + gap) / (th + gap));
			int per = cols * rows;
			int pages = Math.max(1, (items.size() + per - 1) / per);
			allPage = Math.min(allPage, pages - 1);
			for (int i = 0; i < per; i++) {
				int idx = allPage * per + i;
				if (idx >= items.size()) break;
				tile(gridX() + (i % cols) * (tw + gap), y0 + (i / cols) * (th + gap), tw, th, items.get(idx), false);
			}
			if (pages > 1) {
				LobbyButton prev = addRenderableWidget(new LobbyButton(gridX() + gridW() - 52, height - 26, 24, 18, Component.literal("<"), LobbyButton.Style.PANEL, b -> { allPage--; rebuildWidgets(); }));
				LobbyButton next = addRenderableWidget(new LobbyButton(gridX() + gridW() - 24, height - 26, 24, 18, Component.literal(">"), LobbyButton.Style.PANEL, b -> { allPage++; rebuildWidgets(); }));
				prev.active = allPage > 0;
				next.active = allPage < pages - 1;
			}
		}

		// preview on the right
		int px = panelX(), pw = panelW();
		int ph = Math.max(50, height - 30 - 40 - 110);
		int aw = (int) (ph * 0.7f);
		preview = LobbyAvatar.create(aw, ph, this::previewSkin);
		if (preview != null) {
			preview.emote(() -> selected != null && selected.kind() == Kind.EMOTE ? selected.id() : PartyClient.myEmote(),
				() -> selected != null && selected.kind() == Kind.EMOTE ? selectedAt : PartyClient.myEmoteStart())
				.glow(() -> selected != null && selected.kind() == Kind.PAD ? Progression.color(Progression.PADS, selected.id()) : 0)
				.facing(selected != null && selected.kind() == Kind.BACK ? 200f : 24f);
			preview.place(px + pw / 2 - aw / 2, 40, aw, ph);
			preview.visible = showsAvatar();
			addRenderableWidget(preview);
		}

		// buy / equip, wishlist and gift
		int by = height - 30 - 22;
		if (selected != null) {
			int half = (pw - 3) / 2;
			Shop.Item sel = selected;
			if (!selected.owned()) {
				boolean wished = Progression.wished(selected.key());
				addRenderableWidget(new LobbyButton(px, by - 17, half, 14, Component.literal(wished ? "♥ WISHLISTED" : "♡ WISHLIST"), LobbyButton.Style.PANEL, b -> {
					Progression.toggleWish(sel.key());
					status = Progression.wished(sel.key()) ? "Added to your wishlist: you'll get a pop-up when it's on sale" : "Removed from your wishlist";
					statusColor = Theme.TEXT_DIM;
					rebuildWidgets();
				}).selected(wished).textScale(1f)).setTooltip(Tooltip.create(Component.literal("Get a pop-up when it's in the daily deals")));
			}
			addRenderableWidget(new LobbyButton(selected.owned() ? px : px + half + 3, by - 17, selected.owned() ? pw : half, 14, Component.literal("GIFT"), LobbyButton.Style.PANEL,
				b -> minecraft.gui.setScreen(new GiftScreen(this, sel))).textScale(1f)).setTooltip(Tooltip.create(Component.literal("Buy it for a friend")));
			if (selected.owned()) {
				addRenderableWidget(new LobbyButton(px, by, pw, 20, Component.literal(equippedNow(selected) ? "EQUIPPED" : selected.kind() == Kind.EMOTE ? "PLAY IT" : "EQUIP"),
					LobbyButton.Style.ACTION, b -> equip(selected)).textScale(1f)).active = !equippedNow(selected);
			} else if (confirming) {
				int h2 = (pw - 4) / 2;
				addRenderableWidget(new LobbyButton(px, by, h2, 20, Component.literal("YES, BUY"), LobbyButton.Style.ACTION, b -> buy()).textScale(1f));
				addRenderableWidget(new LobbyButton(px + h2 + 4, by, h2, 20, Component.literal("CANCEL"), LobbyButton.Style.PANEL, b -> { confirming = false; rebuildWidgets(); }));
			} else {
				int cost = Shop.price(selected);
				LobbyButton buy = addRenderableWidget(new LobbyButton(px, by, pw, 20, Component.literal("BUY  ◆ " + cost), LobbyButton.Style.ACTION, b -> { confirming = true; rebuildWidgets(); }).textScale(1f));
				if (Progression.coins() < cost) {
					buy.active = false;
					buy.setTooltip(Tooltip.create(Component.literal("You need " + (cost - Progression.coins()) + " more coins. Earn them by levelling up, challenges and playing.")));
				}
			}
		}

		addRenderableWidget(new LobbyButton(12, height - 26, 70, 18, Component.literal("< BACK"), LobbyButton.Style.PANEL, b -> onClose()));
		addRenderableWidget(new LobbyButton(86, height - 26, 60, 18, Component.literal("LOCKER"), LobbyButton.Style.PANEL, b -> minecraft.gui.setScreen(new LockerScreen(this))));
		addRenderableWidget(new LobbyButton(150, height - 26, 60, 18, Component.literal("PASS"), LobbyButton.Style.PANEL, b -> minecraft.gui.setScreen(new LevelScreen(this))));
	}

	private int tab(int x, int y, String label, boolean on, Runnable go) {
		int w = font.width(label) + 12;
		addRenderableWidget(new LobbyButton(x, y, w, 14, Component.literal(label), LobbyButton.Style.TAB, b -> { go.run(); confirming = false; rebuildWidgets(); }).selected(on));
		return w + 4;
	}

	private void tile(int x, int y, int w, int h, Shop.Item item, boolean big) {
		LobbyButton t = addRenderableWidget(new LobbyButton(x, y, w, h, Component.empty(), LobbyButton.Style.PANEL, b -> {
			selected = item;
			selectedAt = System.currentTimeMillis();
			confirming = false;
			status = "";
			rebuildWidgets();
		}).selected(item.equals(selected)));
		tiles.add(t);
		tileItems.add(item);
		tileBig.add(big);
	}

	private boolean showsAvatar() {
		if (selected == null) return true;
		return switch (selected.kind()) {
			case OUTFIT, HAT, BACK, EMOTE, PAD -> true;
			default -> false;
		};
	}

	private PlayerSkin previewSkin() {
		PlayerSkin fallback = SkinLibrary.lobbySkin().get();
		if (selected == null) return fallback;
		PlayerSkin s = switch (selected.kind()) {
			case OUTFIT -> SkinLibrary.preview("outfit:" + selected.id(), Gear.hatId(), Gear.backId());
			case HAT -> SkinLibrary.preview(null, selected.id(), Gear.backId());
			case BACK -> SkinLibrary.preview(null, Gear.hatId(), selected.id());
			default -> null;
		};
		return s != null ? s : fallback;
	}

	private void buy() {
		if (selected == null) return;
		confirming = false;
		switch (Shop.buy(selected)) {
			case BOUGHT -> { status = "It's yours! " + selected.name() + " - press EQUIP."; statusColor = Theme.ACTION; }
			case OWNED -> { status = "You already have that."; statusColor = Theme.TEXT_DIM; }
			case TOO_POOR -> { status = "Not enough coins yet."; statusColor = Theme.DANGER; }
		}
		rebuildWidgets();
	}

	private static boolean equippedNow(Shop.Item i) {
		return switch (i.kind()) {
			case OUTFIT -> ("outfit:" + i.id()).equals(LobbyConfig.get("equippedSkin", ""));
			case HAT -> i.id().equals(Gear.hatId());
			case BACK -> i.id().equals(Gear.backId());
			case BANNER -> i.id().equals(Progression.bannerId());
			case FRAME -> i.id().equals(Progression.frameId());
			case EFFECT -> i.id().equals(Progression.effectId());
			case TITLE -> i.id().equals(Progression.titleId());
			case PAD -> i.id().equals(Progression.padId());
			case TAG -> i.id().equals(Progression.tagId());
			default -> false;
		};
	}

	/** Put on something you own. */
	private void equip(Shop.Item i) {
		switch (i.kind()) {
			case OUTFIT -> {
				SkinLibrary.Entry e = SkinLibrary.byKey("outfit:" + i.id());
				if (e == null) break;
				boolean slim = e.defaultModel() == PlayerModelType.SLIM;
				LobbyConfig.set("equippedSkin", e.key);
				LobbyConfig.set("equippedModel", slim ? "slim" : "wide");
				SkinLibrary.gearChanged();
				var share = SkinLibrary.currentForSquad();
				if (share != null) {
					PartyClient.shareSkin(share.png(), share.slim());
					dev.squadlobby.client.skins.SkinUploader.upload(share.png(), share.slim()); // so everyone in game sees it too
				}
				Progression.event("skin", 1);
			}
			case HAT, BACK -> {
				Gear.equip(Gear.byId(i.id()), true);
				SkinLibrary.gearChanged();
				Progression.event("gear", 1);
			}
			case EMOTE -> { PartyClient.emote(i.id()); selectedAt = System.currentTimeMillis(); }
			case BANNER -> Progression.chooseBanner(Progression.byId(Progression.BANNERS, i.id()));
			case FRAME -> Progression.chooseFrame(Progression.byId(Progression.FRAMES, i.id()));
			case EFFECT -> Progression.chooseEffect(Progression.byId(Progression.EFFECTS, i.id()));
			case TITLE -> Progression.chooseTitle(Progression.titleById(i.id()));
			case PAD -> Progression.choose(true, Progression.byId(Progression.PADS, i.id()));
			case TAG -> Progression.choose(false, Progression.byId(Progression.TAGS, i.id()));
			default -> {}
		}
		PartyClient.profileChanged();
		status = i.kind() == Kind.EMOTE ? "Add it to your emote wheel in Locker > EMOTES" : "Equipped " + i.name() + "!";
		statusColor = Theme.ACTION;
		rebuildWidgets();
	}

	@Override
	public void tick() {
		tickCount++;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (page == Page.ALL) {
			if (sy < 0) allPage++; else if (allPage > 0) allPage--;
			rebuildWidgets();
			return true;
		}
		return super.mouseScrolled(mx, my, sx, sy);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		if (minecraft.level != null) g.fill(0, 0, width, height, 0xB0000000);
		else Theme.background(g, width, height, tickCount + partialTick);
		Theme.panel(g, panelX() - 6, 32, panelW() + 12, height - 32 - 32, false);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		Theme.bigText(g, font, "ITEM SHOP", 12, 10, 2f, Theme.TEXT);
		String coins = "◆ " + Progression.coins();
		Theme.bigText(g, font, coins, width - 12 - font.width(coins) * 3 / 2, 12, 1.5f, 0xFFFFD54A);
		String refresh = "New items in " + Shop.refreshesIn();
		g.text(font, refresh, width - 12 - font.width(coins) * 3 / 2 - font.width(refresh) - 10, 16, Theme.TEXT_DIM, false);

		if (page == Page.TODAY) {
			g.text(font, "FEATURED", gridX(), featuredLabelY, 0xFFFFB020, true);
			g.text(font, "DAILY DEALS  -25%", gridX(), dailyLabelY, Theme.ACTION, true);
		}
		for (int i = 0; i < tiles.size(); i++) drawTile(g, tiles.get(i), tileItems.get(i), tileBig.get(i));

		// details of the selected item
		int px = panelX(), pw = panelW();
		if (selected != null) {
			if (!showsAvatar()) drawProfilePreview(g, px, 44, pw, selected);
			int ty = height - 30 - 22 - 17 - 36;
			Shop.Rarity r = selected.rarity();
			g.centeredText(font, Theme.trim(font, selected.name(), pw), px + pw / 2, ty, Theme.TEXT);
			String sub = r.label + "  " + selected.kindName().toUpperCase();
			g.centeredText(font, Theme.trim(font, sub, pw), px + pw / 2, ty + 11, r.color);
			String price = selected.owned() ? "OWNED" : Shop.onSale(selected) ? "◆ " + Shop.price(selected) + "  (was " + selected.price() + ")" : "◆ " + Shop.price(selected);
			g.centeredText(font, price, px + pw / 2, ty + 22, selected.owned() ? Theme.ACTION : 0xFFFFD54A);
			if (confirming) g.centeredText(font, "Spend " + Shop.price(selected) + " of your " + Progression.coins() + " coins?", px + pw / 2, ty - 11, Theme.TEXT);
		}
		// messages (bought, wishlisted...) show in the item panel, above the item's name
		if (!status.isEmpty()) {
			var lines = font.split(Component.literal(status), pw - 4);
			int sy = height - 30 - 22 - 17 - 36 - 4 - lines.size() * 10;
			Theme.round(g, px - 2, sy - 2, pw + 4, lines.size() * 10 + 3, 3, 0xC0000000, 0xC0000000);
			for (int i = 0; i < lines.size(); i++) g.centeredText(font, lines.get(i), px + pw / 2, sy + i * 10, statusColor);
		}
	}

	private void drawTile(GuiGraphicsExtractor g, LobbyButton t, Shop.Item item, boolean big) {
		int x = t.getX(), y = t.getY(), w = t.getWidth(), h = t.getHeight();
		int rc = item.rarity().color;
		g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, (rc & 0xFFFFFF) | 0x30000000, (rc & 0xFFFFFF) | 0x08000000);
		g.fill(x + 2, y + h - 3, x + w - 2, y + h - 1, rc);
		// icon
		int iconH = h - 22;
		drawIcon(g, item, x + w / 2, y + 3, iconH, big);
		g.text(font, Theme.trim(font, item.name(), w - 6), x + 4, y + h - 21, Theme.TEXT, true);
		String price = item.owned() ? "OWNED" : "◆ " + Shop.price(item);
		g.text(font, price, x + 4, y + h - 11, item.owned() ? Theme.ACTION : 0xFFFFD54A, false);
		if (Shop.onSale(item) && !item.owned()) {
			String old = Integer.toString(item.price());
			int ox = x + 4 + font.width(price) + 4;
			if (ox + font.width(old) < x + w - 4) {
				g.text(font, old, ox, y + h - 11, 0xFF8A86A8, false);
				g.fill(ox, y + h - 7, ox + font.width(old), y + h - 6, 0xFF8A86A8);
			}
		}
		if (big) ProfileArt.pill(g, font, item.rarity().label, x + w - font.width(item.rarity().label) - 10, y + h - 14, rc);
		if (Progression.wished(item.key()) && !item.owned()) g.text(font, "♥", x + 4, y + 3, 0xFFFF6AB0, true);
	}

	/** A small picture of the item, centred on cx. */
	private void drawIcon(GuiGraphicsExtractor g, Shop.Item item, int cx, int y, int h, boolean big) {
		if (h < 10) return;
		Font f = font;
		switch (item.kind()) {
			case OUTFIT -> {
				SkinLibrary.Entry e = SkinLibrary.byKey("outfit:" + item.id());
				if (e == null) return;
				float sc = Math.min(h / 32f, 3f);
				doll(g, e.texture(e.defaultModel()), cx - (int) (8 * sc), y, sc);
			}
			case HAT, BACK -> {
				Gear.Item gi = Gear.byId(item.id());
				if (gi == null) return;
				int px = Math.max(2, Math.min(h / (item.kind() == Kind.HAT ? 9 : 13), 5));
				int fw = 8 * px, fh = (item.kind() == Kind.HAT ? 8 : 12) * px;
				int x0 = cx - fw / 2;
				if (item.kind() == Kind.HAT) { // on your face
					var me = SkinFetcher.get(minecraft.getUser().getProfileId());
					if (me != null) g.blit(RenderPipelines.GUI_TEXTURED, me.texture(), x0, y, 8f, 8f, fw, fw, 8, 8, 64, 64);
					else g.fill(x0, y, x0 + fw, y + fw, 0xFFC89A6A);
				} else {
					g.fill(x0, y, x0 + fw, y + fh, 0xFF3A3360);
				}
				for (int py = 0; py < (item.kind() == Kind.HAT ? 8 : 12); py++) for (int qx = 0; qx < 8; qx++) {
					int c = gi.painter().paint(item.kind() == Kind.HAT ? Gear.Face.FRONT : Gear.Face.BACK, qx, py);
					if (c != 0) g.fill(x0 + qx * px, y + py * px, x0 + qx * px + px, y + py * px + px, c);
				}
			}
			case EMOTE -> Theme.bigCenteredText(g, f, "♫", cx, y + h / 2 - 8, Math.min(3f, h / 14f), 0xFFFFE9A8);
			case BANNER -> ProfileArt.banner(g, cx - Math.min(40, h * 2) , y + 2, Math.min(80, h * 4), Math.min(h - 4, 24), item.id());
			case FRAME -> {
				int s = Math.min(h - 8, 24);
				var me = SkinFetcher.get(minecraft.getUser().getProfileId());
				if (me != null) g.blit(RenderPipelines.GUI_TEXTURED, me.texture(), cx - s / 2, y + 4, 8f, 8f, s, s, 8, 8, 64, 64);
				else g.fill(cx - s / 2, y + 4, cx + s / 2, y + 4 + s, 0xFF3A3360);
				ProfileArt.frame(g, cx - s / 2, y + 4, s, item.id());
			}
			case EFFECT -> {
				int w = Math.min(80, h * 3);
				Theme.round(g, cx - w / 2, y + 1, w, h - 2, 4, 0xFF141020, 0xFF0A0814);
				ProfileArt.effect(g, cx - w / 2 + 2, y + 2, w - 4, h - 4, item.id());
			}
			case TITLE -> g.centeredText(f, Theme.trim(f, item.name(), 90), cx, y + h / 2 - 4, 0xFFFFD54A);
			case PAD -> {
				int c = Progression.color(Progression.PADS, item.id());
				int rx = Math.min(30, h), ry = Math.max(3, rx / 4);
				for (int dy = -ry; dy <= ry; dy++) {
					int half = (int) (rx * Math.sqrt(Math.max(0, 1f - dy * dy / (float) (ry * ry))));
					g.fill(cx - half, y + h / 2 + dy, cx + half, y + h / 2 + dy + 1, (c & 0xFFFFFF) | 0xB0000000);
				}
			}
			case TAG -> Theme.bigCenteredText(g, f, minecraft.getUser().getName(), cx, y + h / 2 - 5, 1f, Progression.color(Progression.TAGS, item.id()));
			default -> {}
		}
	}

	/** Head, body, arms and legs laid out flat from a skin texture, `sc` pixels per skin pixel. */
	static void doll(GuiGraphicsExtractor g, Identifier tex, int x, int y, float sc) {
		blitPart(g, tex, x + 4 * sc, y, 8, 8, 8, 8, sc);                 // head
		blitPart(g, tex, x + 4 * sc, y, 40, 8, 8, 8, sc);                // hat layer
		blitPart(g, tex, x + 4 * sc, y + 8 * sc, 20, 20, 8, 12, sc);     // body
		blitPart(g, tex, x + 4 * sc, y + 8 * sc, 20, 36, 8, 12, sc);     // jacket layer
		blitPart(g, tex, x, y + 8 * sc, 44, 20, 4, 12, sc);              // right arm
		blitPart(g, tex, x + 12 * sc, y + 8 * sc, 36, 52, 4, 12, sc);    // left arm
		blitPart(g, tex, x + 4 * sc, y + 20 * sc, 4, 20, 4, 12, sc);     // right leg
		blitPart(g, tex, x + 8 * sc, y + 20 * sc, 20, 52, 4, 12, sc);    // left leg
	}

	private static void blitPart(GuiGraphicsExtractor g, Identifier tex, float x, float y, int u, int v, int w, int h, float sc) {
		g.blit(RenderPipelines.GUI_TEXTURED, tex, Math.round(x), Math.round(y), u, v, Math.round(w * sc), Math.round(h * sc), w, h, 64, 64);
	}

	/** Banners, frames, effects, titles and name colours: a mini profile card with the item on it. */
	private void drawProfilePreview(GuiGraphicsExtractor g, int x, int y, int w, Shop.Item item) {
		int h = Math.max(70, Math.min(120, height - 30 - 22 - 44 - y - 6));
		String banner = item.kind() == Kind.BANNER ? item.id() : Progression.bannerId();
		String frame = item.kind() == Kind.FRAME ? item.id() : Progression.frameId();
		String effect = item.kind() == Kind.EFFECT ? item.id() : Progression.effectId();
		Theme.round(g, x, y, w, h, 8, 0xF0141020, 0xF00A0814);
		ProfileArt.banner(g, x, y, w, 30, banner);
		ProfileArt.effect(g, x + 2, y + 2, w - 4, h - 4, effect);
		int fs = 26, fx = x + 8, fy = y + 18;
		var me = SkinFetcher.get(minecraft.getUser().getProfileId());
		if (me != null) {
			g.blit(RenderPipelines.GUI_TEXTURED, me.texture(), fx, fy, 8f, 8f, fs, fs, 8, 8, 64, 64);
			g.blit(RenderPipelines.GUI_TEXTURED, me.texture(), fx, fy, 40f, 8f, fs, fs, 8, 8, 64, 64);
		} else g.fill(fx, fy, fx + fs, fy + fs, 0xFF3A3360);
		ProfileArt.frame(g, fx, fy, fs, frame);
		int tag = item.kind() == Kind.TAG ? Progression.color(Progression.TAGS, item.id()) : Progression.color(Progression.TAGS, Progression.tagId());
		if (tag == 0) tag = Theme.TEXT;
		g.text(font, Theme.trim(font, minecraft.getUser().getName(), w - fs - 20), fx + fs + 6, y + 34, tag, true);
		String title = item.kind() == Kind.TITLE ? item.name().replace("\"", "") : Progression.titleById(Progression.titleId()).text();
		g.text(font, Theme.trim(font, title, w - fs - 20), fx + fs + 6, y + 45, 0xFFFFD54A, false);
	}
}
