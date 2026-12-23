package dev.squadlobby.client.screen;

import dev.squadlobby.client.Progression;
import dev.squadlobby.client.Shop;
import dev.squadlobby.client.party.PartyClient;
import dev.squadlobby.client.party.Social;
import dev.squadlobby.client.skins.SkinFetcher;
import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.Notify;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Gift a shop item to a friend: pick them (or type any Minecraft name), confirm, done. They get a pop-up and
 * the item, even if they're offline right now (it waits for them). If they already have it, they get coins.
 */
public class GiftScreen extends Screen {
	private final Screen parent;
	private final Shop.Item item;
	private final List<String> people = new ArrayList<>();
	private String pick;
	private EditBox nameBox;
	private String status = "";
	private int statusColor = Theme.TEXT_DIM;
	private int page, tickCount;
	private boolean sending;

	public GiftScreen(Screen parent, Shop.Item item) {
		super(Component.literal("Send a gift"));
		this.parent = parent;
		this.item = item;
	}

	private int rowH() { return 20; }
	private int rows() { return Math.max(1, (height - 110 - 36) / rowH()); }

	@Override
	protected void init() {
		people.clear();
		people.addAll(Social.people());
		int x = 14, w = Math.min(300, width - 28);
		int price = Shop.price(item);
		nameBox = addRenderableWidget(new EditBox(font, x, 74, w - 74, 16, Component.literal("Name")));
		nameBox.setMaxLength(16);
		nameBox.setHint(Component.literal("Any Minecraft name..."));
		addRenderableWidget(new LobbyButton(x + w - 70, 74, 70, 16, Component.literal("PICK"), LobbyButton.Style.PANEL, b -> {
			String n = nameBox.getValue().strip();
			if (n.length() >= 3) { pick = n; status = ""; rebuildWidgets(); }
		}).textScale(1f));
		int y = 100;
		int rows = rows();
		int pages = Math.max(1, (people.size() + rows - 1) / rows);
		page = Math.min(page, pages - 1);
		for (int i = 0; i < rows; i++) {
			int idx = page * rows + i;
			if (idx >= people.size()) break;
			String n = people.get(idx);
			addRenderableWidget(new LobbyButton(x, y, w, rowH() - 2, Component.empty(), LobbyButton.Style.PANEL, b -> { pick = n; status = ""; rebuildWidgets(); })
				.selected(n.equalsIgnoreCase(pick)));
			y += rowH();
		}
		if (pages > 1) {
			LobbyButton prev = addRenderableWidget(new LobbyButton(x + w - 52, height - 26, 24, 18, Component.literal("<"), LobbyButton.Style.PANEL, b -> { page--; rebuildWidgets(); }));
			LobbyButton next = addRenderableWidget(new LobbyButton(x + w - 24, height - 26, 24, 18, Component.literal(">"), LobbyButton.Style.PANEL, b -> { page++; rebuildWidgets(); }));
			prev.active = page > 0;
			next.active = page < pages - 1;
		}
		int sx = Math.min(width - 160, x + w + 16), sw = width - sx - 14;
		if (sw >= 120) {
			LobbyButton send = addRenderableWidget(new LobbyButton(sx, 100, sw, 24, Component.literal(pick == null ? "PICK SOMEONE" : "GIFT FOR ◆ " + price),
				LobbyButton.Style.ACTION, b -> send()).textScale(1f));
			send.active = pick != null && !sending && Progression.coins() >= price;
		}
		addRenderableWidget(new LobbyButton(12, height - 26, 70, 18, Component.literal("< BACK"), LobbyButton.Style.PANEL, b -> onClose()));
	}

	private void send() {
		if (pick == null || sending) return;
		int price = Shop.price(item);
		if (!Progression.spend(price)) { status = "Not enough coins"; statusColor = Theme.DANGER; return; }
		sending = true;
		String to = pick;
		status = "Sending...";
		rebuildWidgets();
		PartyClient.sendGift(to, item.kind().name(), item.id(), ok -> {
			sending = false;
			if (ok) {
				Progression.addStat("giftsSent", 1);
				Progression.checkGoals();
				status = "Gift sent to " + to + "! They'll get it right away, or next time they play.";
				statusColor = Theme.ACTION;
				Notify.push(Notify.Kind.SHOP, "Gift sent to " + to, item.name() + " for " + price + " coins", PartyClient.uuidOf(to), to, "shop");
			} else {
				Progression.addCoins(price); // refund
				status = "Couldn't find a player called " + to + " (coins refunded)";
				statusColor = Theme.DANGER;
			}
			rebuildWidgets();
		});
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
		Theme.bigText(g, font, "SEND A GIFT", 14, 10, 2f, Theme.TEXT);
		g.text(font, Theme.trim(font, item.name() + "  •  " + item.rarity().label + " " + item.kindName(), width - 28), 14, 34, item.rarity().color, true);
		String coins = "◆ " + Progression.coins();
		g.text(font, coins, width - 14 - font.width(coins), 16, 0xFFFFD54A, true);
		g.text(font, "WHO GETS IT?", 14, 62, Theme.ACCENT, true);
		int x = 14, w = Math.min(300, width - 28), y = 100;
		int rows = rows();
		if (people.isEmpty()) g.textWithWordWrap(font, Component.literal("No friends yet - type a name above."), x, y + 4, w, Theme.TEXT_DIM, false);
		for (int i = 0; i < rows; i++) {
			int idx = page * rows + i;
			if (idx >= people.size()) break;
			String n = people.get(idx);
			UUID id = PartyClient.uuidOf(n);
			var skin = id == null ? null : SkinFetcher.get(id);
			if (skin != null) {
				g.blit(RenderPipelines.GUI_TEXTURED, skin.texture(), x + 3, y + 2, 8f, 8f, 14, 14, 8, 8, 64, 64);
				g.blit(RenderPipelines.GUI_TEXTURED, skin.texture(), x + 3, y + 2, 40f, 8f, 14, 14, 8, 8, 64, 64);
			} else g.fill(x + 3, y + 2, x + 17, y + 16, 0xFF3A3360);
			g.text(font, n, x + 22, y + 5, Theme.TEXT, false);
			String st = PartyClient.presenceOf(n);
			g.text(font, Theme.trim(font, st == null ? "Offline (gets it next time)" : st, w - font.width(n) - 40), x + 30 + font.width(n), y + 5, st == null ? Theme.TEXT_DIM : Theme.ACTION, false);
			y += rowH();
		}
		int sx = Math.min(width - 160, x + w + 16), sw = width - sx - 14;
		if (sw >= 120) {
			g.textWithWordWrap(font, Component.literal(pick == null ? "Pick who to send it to." : "Send " + item.name() + " to " + pick + "?"), sx, 130, sw, Theme.TEXT, false);
		}
		if (!status.isEmpty()) g.centeredText(font, Theme.trim(font, status, width - 120), width / 2 + 30, height - 21, statusColor);
	}
}
