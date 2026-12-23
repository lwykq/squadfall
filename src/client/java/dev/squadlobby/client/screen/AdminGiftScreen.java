package dev.squadlobby.client.screen;

import com.google.gson.JsonObject;
import dev.squadlobby.client.Progression;
import dev.squadlobby.client.Progression.Kind;
import dev.squadlobby.client.Shop;
import dev.squadlobby.client.party.Admins;
import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Admin: gift a player ANY item, from the shop or the pass, for free. They get the gift screen. */
public class AdminGiftScreen extends Screen {
	private enum Cat { OUTFITS, HATS, BACK, EMOTES, PROFILE, COLOURS, THEMES }

	private record Item(Kind kind, String id, String name, String from) {}

	private static Cat cat = Cat.OUTFITS;
	private final Screen parent;
	private final String who;
	private final List<Item> items = new ArrayList<>();
	private Item pick;
	private String status = "";
	private int page, tickCount;

	public AdminGiftScreen(Screen parent, String who) {
		super(Component.literal("Gift an item"));
		this.parent = parent;
		this.who = who;
	}

	private static boolean in(Cat c, Kind k) {
		return switch (c) {
			case OUTFITS -> k == Kind.OUTFIT;
			case HATS -> k == Kind.HAT;
			case BACK -> k == Kind.BACK;
			case EMOTES -> k == Kind.EMOTE;
			case PROFILE -> k == Kind.BANNER || k == Kind.FRAME || k == Kind.EFFECT || k == Kind.TITLE;
			case COLOURS -> k == Kind.PAD || k == Kind.TAG;
			case THEMES -> k == Kind.THEME;
		};
	}

	@Override
	protected void init() {
		// every item: shop + pass (each once)
		Map<String, Item> all = new LinkedHashMap<>();
		for (Shop.Item s : Shop.all()) all.put(s.key(), new Item(s.kind(), s.id(), s.name(), "shop"));
		for (Progression.Reward r : Progression.rewards())
			if (r.level() > 1) all.putIfAbsent(r.kind().name() + ":" + r.id(), new Item(r.kind(), r.id(), r.name(), "LV " + r.level()));
		items.clear();
		for (Item i : all.values()) if (in(cat, i.kind)) items.add(i);

		int x = 12;
		for (Cat c : Cat.values()) {
			int w = font.width(c.name()) + 8;
			if (x + w > width - 12) break;
			addRenderableWidget(new LobbyButton(x, 32, w, 14, Component.literal(c.name()), LobbyButton.Style.TAB, b -> { cat = c; page = 0; pick = null; rebuildWidgets(); }).selected(cat == c));
			x += w + 2;
		}
		int cols = Math.max(1, (width - 24 + 4) / 104), tw = (width - 24 - (cols - 1) * 4) / cols;
		int rows = Math.max(1, (height - 52 - 60) / 20), per = cols * rows;
		int pages = Math.max(1, (items.size() + per - 1) / per);
		page = Math.min(page, pages - 1);
		for (int i = 0; i < per; i++) {
			int idx = page * per + i;
			if (idx >= items.size()) break;
			Item it = items.get(idx);
			addRenderableWidget(new LobbyButton(12 + (i % cols) * (tw + 4), 52 + (i / cols) * 20, tw, 18, Component.literal(Theme.trim(font, it.name, tw - 8)),
				LobbyButton.Style.PANEL, b -> { pick = it; status = ""; rebuildWidgets(); }).selected(it.equals(pick)).textScale(1f));
		}
		if (pages > 1) {
			LobbyButton prev = addRenderableWidget(new LobbyButton(width - 64, height - 26, 24, 18, Component.literal("<"), LobbyButton.Style.PANEL, b -> { page--; rebuildWidgets(); }));
			LobbyButton next = addRenderableWidget(new LobbyButton(width - 36, height - 26, 24, 18, Component.literal(">"), LobbyButton.Style.PANEL, b -> { page++; rebuildWidgets(); }));
			prev.active = page > 0;
			next.active = page < pages - 1;
		}
		if (pick != null) {
			addRenderableWidget(new LobbyButton(width / 2 - 70, height - 50, 140, 18, Component.literal("GIFT TO " + who.toUpperCase()), LobbyButton.Style.ACTION, b -> {
				JsonObject a = new JsonObject();
				a.addProperty("kind", pick.kind.name());
				a.addProperty("id", pick.id);
				status = "Sending...";
				Admins.command(who, "gift", a, r -> status = r.startsWith("Sent") ? pick.name + " sent to " + who + "!" : r);
			}).textScale(1f)).active = Admins.canCommand();
		}
		addRenderableWidget(new LobbyButton(12, height - 26, 70, 18, Component.literal("< BACK"), LobbyButton.Style.PANEL, b -> onClose()));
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
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		if (minecraft.level != null) g.fill(0, 0, width, height, 0xB8000000);
		else Theme.background(g, width, height, tickCount + partialTick);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		Theme.bigText(g, font, "GIFT TO " + who.toUpperCase(), 12, 10, 1.5f, 0xFFFFD54A);
		g.text(font, "Free, from you as admin. Any item from the shop or the pass.", 12 + (int) (font.width("GIFT TO " + who.toUpperCase()) * 1.5f) + 10, 15, Theme.TEXT_DIM, false);
		if (pick != null) g.centeredText(font, pick.name + "  •  " + Progression.kindName(pick.kind) + "  •  " + pick.from, width / 2, height - 62, Theme.TEXT);
		if (!status.isEmpty()) g.centeredText(font, Theme.trim(font, status, width - 180), width / 2, height - 21, status.endsWith("!") ? Theme.ACTION : Theme.TEXT_DIM);
	}
}
