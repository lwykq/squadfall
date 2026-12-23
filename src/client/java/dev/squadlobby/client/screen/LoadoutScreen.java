package dev.squadlobby.client.screen;

import dev.squadlobby.client.skins.Gear;
import dev.squadlobby.client.skins.Loadouts;
import dev.squadlobby.client.skins.SkinLibrary;
import dev.squadlobby.client.ui.LobbyAvatar;
import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.PlayerSkin;

/** Locker > LOADOUTS: 3 saved looks side by side. SAVE puts what you wear now in a slot, WEAR switches to it. */
public class LoadoutScreen extends Screen {
	private final Screen parent;
	private int tickCount;
	private String status = "";

	public LoadoutScreen(Screen parent) {
		super(Component.literal("Loadouts"));
		this.parent = parent;
	}

	private int cardW() { return Math.min(130, (width - 24 - 2 * 8) / 3); }
	private int cardX(int i) { return width / 2 - (3 * cardW() + 16) / 2 + i * (cardW() + 8); }
	private int cardTop() { return 36; }
	private int cardH() { return height - 36 - 34; }

	@Override
	protected void init() {
		int cw = cardW();
		for (int i = 0; i < Loadouts.SLOTS; i++) {
			int slot = i, x = cardX(i);
			Loadouts.Loadout l = Loadouts.get(i);
			if (l != null) {
				int ah = Math.max(40, cardH() - 86), aw = (int) (ah * 0.7f);
				LobbyAvatar a = LobbyAvatar.create(aw, ah, () -> skinFor(slot));
				if (a != null) addRenderableWidget(a.facing(30f).followMouse(false).place(x + cw / 2 - aw / 2, cardTop() + 16, aw, ah));
			}
			int by = cardTop() + cardH() - 22;
			boolean wearing = Loadouts.wearing(i);
			LobbyButton wear = addRenderableWidget(new LobbyButton(x + 4, by, cw / 2 - 6, 16, Component.literal(wearing ? "WEARING" : "WEAR"), LobbyButton.Style.ACTION, b -> {
				if (Loadouts.wear(slot)) status = "Now wearing " + Loadouts.name(slot);
				rebuildWidgets();
			}).textScale(1f));
			wear.active = l != null && !wearing;
			addRenderableWidget(new LobbyButton(x + cw / 2 + 2, by, cw / 2 - 6, 16, Component.literal("SAVE"), LobbyButton.Style.PANEL, b -> {
				Loadouts.save(slot);
				status = "Saved what you're wearing to " + Loadouts.name(slot);
				rebuildWidgets();
			})).setTooltip(Tooltip.create(Component.literal("Save what you're wearing now into this slot")));
		}
		addRenderableWidget(new LobbyButton(12, height - 26, 70, 18, Component.literal("< BACK"), LobbyButton.Style.PANEL, b -> onClose()));
	}

	private PlayerSkin skinFor(int slot) {
		Loadouts.Loadout l = Loadouts.get(slot);
		if (l == null) return SkinLibrary.lobbySkin().get();
		PlayerSkin s = SkinLibrary.preview("loadout" + slot, l.skin(), l.hat(), l.back());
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
		for (int i = 0; i < Loadouts.SLOTS; i++) Theme.panel(g, cardX(i), cardTop(), cardW(), cardH(), Loadouts.wearing(i));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		Theme.bigText(g, font, "LOADOUTS", 12, 10, 2f, Theme.TEXT);
		g.text(font, "Save a whole look, switch with one click", 12 + font.width("LOADOUTS") * 2 + 10, 16, Theme.TEXT_DIM, false);
		int cw = cardW();
		for (int i = 0; i < Loadouts.SLOTS; i++) {
			int x = cardX(i);
			Loadouts.Loadout l = Loadouts.get(i);
			g.centeredText(font, Loadouts.name(i).toUpperCase(), x + cw / 2, cardTop() + 5, Loadouts.wearing(i) ? Theme.ACTION : Theme.ACCENT);
			if (l == null) {
				g.centeredText(font, "Empty", x + cw / 2, cardTop() + cardH() / 2 - 14, Theme.TEXT_DIM);
				g.centeredText(font, "SAVE to keep", x + cw / 2, cardTop() + cardH() / 2 - 2, Theme.TEXT_DIM);
				g.centeredText(font, "your current look", x + cw / 2, cardTop() + cardH() / 2 + 8, Theme.TEXT_DIM);
				continue;
			}
			int ty = cardTop() + cardH() - 62;
			Gear.Item hat = Gear.byId(l.hat()), back = Gear.byId(l.back());
			g.centeredText(font, Theme.trim(font, l.skinName(), cw - 8), x + cw / 2, ty, Theme.TEXT);
			g.centeredText(font, Theme.trim(font, hat == null ? "No hat" : hat.name(), cw - 8), x + cw / 2, ty + 11, 0xFFE0DCF8);
			g.centeredText(font, Theme.trim(font, back == null ? "No back item" : back.name(), cw - 8), x + cw / 2, ty + 22, 0xFFE0DCF8);
		}
		if (!status.isEmpty()) g.centeredText(font, Theme.trim(font, status, width - 120), width / 2 + 30, height - 21, Theme.ACTION);
	}
}
