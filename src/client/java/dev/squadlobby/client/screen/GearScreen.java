package dev.squadlobby.client.screen;

import dev.squadlobby.client.Progression;
import dev.squadlobby.client.party.PartyClient;
import dev.squadlobby.client.skins.Gear;
import dev.squadlobby.client.skins.SkinFetcher;
import dev.squadlobby.client.skins.SkinLibrary;
import dev.squadlobby.client.ui.LobbyAvatar;
import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.ArrayList;
import java.util.List;

/**
 * Locker > HATS & BACK: hats and back items go on top of any skin or outfit (your squad and everyone in game
 * sees them). Click one to wear it, click it again to take it off. Locked ones come from the pass or the shop.
 */
public class GearScreen extends Screen {
	private final Screen parent;
	private final List<LobbyButton> tiles = new ArrayList<>();
	private final List<Gear.Item> tileItems = new ArrayList<>();
	private Gear.Item hovered;
	private Gear.Item selected;
	private String status = "";
	private int statusColor = Theme.TEXT_DIM;
	private int tickCount;
	private static boolean backTab;

	public GearScreen(Screen parent) {
		super(Component.literal("Hats & Back"));
		this.parent = parent;
	}

	private int panelW() { return Math.min(150, width / 3); }
	private int panelX() { return width - panelW() - 14; }

	private static boolean unlocked(Gear.Item i) {
		return Progression.has(i.hat() ? Progression.Kind.HAT : Progression.Kind.BACK, i.id(), i.level());
	}

	@Override
	protected void init() {
		tiles.clear();
		tileItems.clear();
		int left = 14, gridW = panelX() - 14 - left;
		addRenderableWidget(new LobbyButton(left, 34, 50, 14, Component.literal("HATS"), LobbyButton.Style.TAB, b -> { backTab = false; selected = null; rebuildWidgets(); }).selected(!backTab));
		addRenderableWidget(new LobbyButton(left + 54, 34, 76, 14, Component.literal("BACK ITEMS"), LobbyButton.Style.TAB, b -> { backTab = true; selected = null; rebuildWidgets(); }).selected(backTab));
		List<Gear.Item> items = backTab ? Gear.BACKS : Gear.HATS;
		int gap = 4, top = 54, avail = height - 34 - top;
		// biggest tiles that still fit every item on screen
		int ts = 44, cols;
		while (true) {
			cols = Math.max(1, (gridW + gap) / (ts + gap));
			int rows = (items.size() + cols - 1) / cols;
			if (rows * (ts + gap) <= avail || ts <= 26) break;
			ts -= 2;
		}
		layout(items, left, top, ts, gap, cols);

		int pw = panelW(), px = panelX();
		int ph = Math.max(60, height - 40 - 100);
		int aw = (int) (ph * 0.7f);
		LobbyAvatar preview = LobbyAvatar.create(aw, ph, this::previewSkin);
		if (preview != null) {
			boolean back = selected != null && !selected.hat();
			preview.facing(back ? 200f : 24f).place(px + pw / 2 - aw / 2, 40, aw, ph);
			addRenderableWidget(preview);
		}
		int by = height - 30 - 22;
		if (selected != null && !unlocked(selected)) {
			if (selected.level() >= Progression.SHOP) {
				addRenderableWidget(new LobbyButton(px, by, pw, 20, Component.literal("GET IT IN THE SHOP"), LobbyButton.Style.ACTION,
					b -> minecraft.gui.setScreen(new ShopScreen(this))).textScale(1f));
			} else {
				addRenderableWidget(new LobbyButton(px, by, pw, 20, Component.literal("UNLOCKS AT LEVEL " + selected.level()), LobbyButton.Style.PANEL,
					b -> minecraft.gui.setScreen(new LevelScreen(this))).textScale(1f));
			}
		}
		addRenderableWidget(new LobbyButton(14, height - 26, 70, 18, Component.literal("< BACK"), LobbyButton.Style.PANEL, b -> onClose()));
		addRenderableWidget(new LobbyButton(88, height - 26, 70, 18, Component.literal("TAKE OFF"), LobbyButton.Style.PANEL, b -> {
			Gear.equip(Gear.byId(Gear.hatId()), false);
			Gear.equip(Gear.byId(Gear.backId()), false);
			changed("Hat and back item taken off");
		}));
		addRenderableWidget(new LobbyButton(162, height - 26, 60, 18, Component.literal("SHOP"), LobbyButton.Style.ACTION,
			b -> minecraft.gui.setScreen(new ShopScreen(this))).textScale(1f));
	}

	private int layout(List<Gear.Item> items, int x0, int y0, int ts, int gap, int cols) {
		int y = y0;
		for (int i = 0; i < items.size(); i++) {
			Gear.Item it = items.get(i);
			int x = x0 + (i % cols) * (ts + gap);
			y = y0 + (i / cols) * (ts + gap);
			boolean on = it.id().equals(it.hat() ? Gear.hatId() : Gear.backId());
			LobbyButton t = addRenderableWidget(new LobbyButton(x, y, ts, ts, Component.empty(), LobbyButton.Style.PANEL, b -> click(it)).selected(on || it == selected));
			tiles.add(t);
			tileItems.add(it);
		}
		return y + ts;
	}

	private void click(Gear.Item it) {
		selected = it;
		if (!unlocked(it)) {
			status = it.level() >= Progression.SHOP ? it.name() + " is in the item shop" : it.name() + " unlocks at level " + it.level();
			statusColor = 0xFFFFD54A;
			rebuildWidgets();
			return;
		}
		boolean on = it.id().equals(it.hat() ? Gear.hatId() : Gear.backId());
		Gear.equip(it, !on);
		if (!on) Progression.event("gear", 1);
		changed(on ? it.name() + " taken off" : "Wearing " + it.name() + "! Your squad and everyone in game sees it.");
	}

	private void changed(String msg) {
		SkinLibrary.gearChanged();
		var share = SkinLibrary.currentForSquad();
		if (share != null) PartyClient.shareSkin(share.png(), share.slim());
		status = msg;
		statusColor = Theme.ACTION;
		rebuildWidgets();
	}

	private PlayerSkin previewSkin() {
		Gear.Item show = selected;
		if (show == null) return SkinLibrary.lobbySkin().get();
		PlayerSkin s = SkinLibrary.preview(null, show.hat() ? show.id() : Gear.hatId(), show.hat() ? Gear.backId() : show.id());
		return s != null ? s : SkinLibrary.lobbySkin().get();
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
		if (minecraft.level != null) g.fill(0, 0, width, height, 0xB0000000);
		else Theme.background(g, width, height, tickCount + partialTick);
		Theme.panel(g, panelX() - 6, 34, panelW() + 12, height - 34 - 32, false);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		Theme.bigText(g, font, "HATS & BACK", 14, 10, 1.5f, Theme.TEXT);
		String on = (Gear.byId(Gear.hatId()) == null ? "No hat" : Gear.byId(Gear.hatId()).name()) + "  •  " + (Gear.byId(Gear.backId()) == null ? "No back item" : Gear.byId(Gear.backId()).name());
		int wx = 14 + (int) (font.width("HATS & BACK") * 1.5f) + 10;
		g.text(font, Theme.trim(font, "Wearing: " + on, width - wx - 14), wx, 14, Theme.TEXT_DIM, false);
		var me = SkinFetcher.get(minecraft.getUser().getProfileId());
		for (int i = 0; i < tiles.size(); i++) {
			LobbyButton t = tiles.get(i);
			Gear.Item it = tileItems.get(i);
			int ts = t.getWidth();
			int rows = it.hat() ? 8 : 12;
			int px = Math.max(1, Math.min((ts - 14) / rows, 4));
			int fw = 8 * px, fh = rows * px;
			int x0 = t.getX() + (ts - fw) / 2, y0 = t.getY() + 3;
			if (it.hat()) {
				if (me != null) g.blit(RenderPipelines.GUI_TEXTURED, me.texture(), x0, y0, 8f, 8f, fw, fw, 8, 8, 64, 64);
				else g.fill(x0, y0, x0 + fw, y0 + fw, 0xFFC89A6A);
			} else {
				g.fill(x0, y0, x0 + fw, y0 + fh, 0xFF3A3360);
			}
			for (int py = 0; py < rows; py++) for (int qx = 0; qx < 8; qx++) {
				int c = it.painter().paint(it.hat() ? Gear.Face.FRONT : Gear.Face.BACK, qx, py);
				if (c != 0) g.fill(x0 + qx * px, y0 + py * px, x0 + qx * px + px, y0 + py * px + px, c);
			}
			if (!unlocked(it)) { // dimmed, with what unlocks it along the bottom
				g.fill(t.getX() + 1, t.getY() + 1, t.getX() + ts - 1, t.getY() + ts - 1, 0x60000000);
				String lock = it.level() >= Progression.SHOP ? "SHOP" : "LV " + it.level();
				g.fill(t.getX() + 1, t.getY() + ts - 11, t.getX() + ts - 1, t.getY() + ts - 1, 0xC0000000);
				g.centeredText(font, lock, t.getX() + ts / 2, t.getY() + ts - 10, 0xFFFFD54A);
			} else if (it.id().equals(it.hat() ? Gear.hatId() : Gear.backId())) {
				g.centeredText(font, "✔", t.getX() + ts - 6, t.getY() + 2, Theme.ACTION);
			}
			if (t.isHovered()) hovered = it;
		}
		int px = panelX(), pw = panelW();
		Gear.Item info = hovered != null ? hovered : selected;
		if (info != null) {
			int ty = height - 30 - 22 - 24;
			g.centeredText(font, info.name(), px + pw / 2, ty, Theme.TEXT);
			String sub = !unlocked(info) ? (info.level() >= Progression.SHOP ? "Item shop" : "Pass level " + info.level())
				: info.id().equals(info.hat() ? Gear.hatId() : Gear.backId()) ? "Wearing (click to take off)" : "Click to wear";
			g.centeredText(font, sub, px + pw / 2, ty + 11, unlocked(info) ? Theme.ACTION : 0xFFFFD54A);
		}
		hovered = null;
		String line = !status.isEmpty() ? status : "Works on any skin or outfit";
		g.textWithWordWrap(font, Component.literal(line), 150, 33, panelX() - 160, !status.isEmpty() ? statusColor : Theme.TEXT_DIM, false);
	}
}
