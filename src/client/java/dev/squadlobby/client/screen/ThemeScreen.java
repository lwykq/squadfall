package dev.squadlobby.client.screen;

import dev.squadlobby.client.theme.HolidayTheme;
import dev.squadlobby.client.theme.MenuMusic;
import dev.squadlobby.client.theme.ThemeManager;
import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Pick a theme (or Auto, which follows the holidays) and set up the menu music. */
public class ThemeScreen extends Screen {
	private static final int CARD_W = 76, CARD_H = 34, GAP = 6;

	private final Screen parent;
	private final List<LobbyButton> cards = new ArrayList<>();
	private final List<String> cardChoices = new ArrayList<>();
	private int tickCount;

	public ThemeScreen(Screen parent) {
		super(Component.literal("Theme & Music"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		cards.clear();
		cardChoices.clear();
		List<String> choices = new ArrayList<>();
		choices.add(ThemeManager.AUTO);
		for (HolidayTheme t : HolidayTheme.values()) choices.add(t.name());

		int cols = Math.max(1, Math.min(5, (width - 24 + GAP) / (CARD_W + GAP)));
		int gridW = cols * CARD_W + (cols - 1) * GAP;
		int left = (width - gridW) / 2;
		int top = 44;
		String chosen = ThemeManager.choice();
		for (int i = 0; i < choices.size(); i++) {
			String c = choices.get(i);
			int x = left + (i % cols) * (CARD_W + GAP);
			int y = top + (i / cols) * (CARD_H + GAP);
			boolean locked = !ThemeManager.AUTO.equals(c) && !HolidayTheme.valueOf(c).unlocked();
			LobbyButton card = addRenderableWidget(new LobbyButton(x, y, CARD_W, CARD_H, Component.empty(), LobbyButton.Style.PANEL, b -> {
				if (locked) { dev.squadlobby.client.party.PartyClient.say(HolidayTheme.valueOf(c).displayName + " unlocks at level " + HolidayTheme.valueOf(c).unlockLevel); return; }
				ThemeManager.choose(c);
				MenuMusic.restart();
				rebuildWidgets();
			}).selected(c.equals(chosen)));
			if (locked) card.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Squadfall Pass: unlocks at level " + HolidayTheme.valueOf(c).unlockLevel)));
			cards.add(card);
			cardChoices.add(c);
		}

		// ---- music controls ----
		int rows = (choices.size() + cols - 1) / cols;
		int my = top + rows * (CARD_H + GAP) + 18;
		int cx = width / 2;
		MenuMusic.Mode mode = MenuMusic.mode();
		addRenderableWidget(new LobbyButton(cx - 150, my, 96, 18, Component.literal(switch (mode) {
			case THEME -> "MUSIC: THEME";
			case MINECRAFT -> "MUSIC: MINECRAFT";
			case OFF -> "MUSIC: MUTED";
		}), LobbyButton.Style.PANEL, b -> {
			MenuMusic.setMode(MenuMusic.Mode.values()[(mode.ordinal() + 1) % MenuMusic.Mode.values().length]);
			rebuildWidgets();
		}));
		addRenderableWidget(new VolumeSlider(cx - 48, my, 140, 18));
		addRenderableWidget(new LobbyButton(cx + 98, my, 52, 18, Component.literal(mode == MenuMusic.Mode.OFF ? "UNMUTE" : "MUTE"),
			mode == MenuMusic.Mode.OFF ? LobbyButton.Style.ACTION : LobbyButton.Style.DANGER, b -> {
				MenuMusic.setMode(mode == MenuMusic.Mode.OFF ? MenuMusic.Mode.THEME : MenuMusic.Mode.OFF);
				rebuildWidgets();
			}).textScale(1f));

		addRenderableWidget(new LobbyButton(12, height - 28, 70, 18, Component.literal("< BACK"), LobbyButton.Style.PANEL, b -> onClose()));
	}

	private static final class VolumeSlider extends AbstractSliderButton {
		VolumeSlider(int x, int y, int w, int h) {
			super(x, y, w, h, Component.empty(), MenuMusic.volume() / 100.0);
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			setMessage(Component.literal("Volume: " + (int) Math.round(value * 100) + "%"));
		}

		@Override
		protected void applyValue() {
			MenuMusic.setVolume((int) Math.round(value * 100));
		}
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
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		Theme.background(g, width, height, tickCount + partialTick);
		// colour swatches behind each card
		for (int i = 0; i < cards.size(); i++) {
			LobbyButton card = cards.get(i);
			String c = cardChoices.get(i);
			HolidayTheme t = ThemeManager.AUTO.equals(c) ? HolidayTheme.forDate(LocalDate.now()) : HolidayTheme.valueOf(c);
			int x = card.getX(), y = card.getY();
			g.fillGradient(x, y, x + CARD_W, y + CARD_H, t.bgTop, t.bgBottom);
			g.fill(x, y + CARD_H - 4, x + CARD_W / 2, y + CARD_H, t.accent);
			g.fill(x + CARD_W / 2, y + CARD_H - 4, x + CARD_W, y + CARD_H, t.action);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		Theme.bigText(g, font, "THEME & MUSIC", 12, 10, 2f, Theme.TEXT);
		HolidayTheme today = HolidayTheme.forDate(LocalDate.now());
		String chosen = ThemeManager.choice();
		for (int i = 0; i < cards.size(); i++) {
			LobbyButton card = cards.get(i);
			String c = cardChoices.get(i);
			boolean auto = ThemeManager.AUTO.equals(c);
			String name = auto ? "AUTO" : HolidayTheme.valueOf(c).displayName;
			int x = card.getX(), y = card.getY();
			g.centeredText(font, Theme.trim(font, name, CARD_W - 6), x + CARD_W / 2, y + 7, Theme.TEXT);
			if (auto) g.centeredText(font, Theme.trim(font, "Now: " + today.displayName, CARD_W - 4), x + CARD_W / 2, y + 18, 0xFFDDDDDD);
			else if (!HolidayTheme.valueOf(c).unlocked()) {
				g.fill(x, y, x + CARD_W, y + CARD_H, 0x90000000);
				g.centeredText(font, "LOCKED  LV " + HolidayTheme.valueOf(c).unlockLevel, x + CARD_W / 2, y + 19, 0xFFFFD54A);
			}
			if (c.equals(chosen)) g.outline(x - 1, y - 1, CARD_W + 2, CARD_H + 2, Theme.TEXT);
		}
		int rows = (cards.size() + 4) / 5;
		String hint = ThemeManager.isAuto()
			? "Auto switches by itself on holidays (Christmas, Halloween, Easter...)."
			: "Pick AUTO to follow the holidays. Year-round themes unlock with the Squadfall Pass.";
		g.centeredText(font, hint, width / 2, 32, Theme.TEXT_DIM);
		String playing = MenuMusic.mode() == MenuMusic.Mode.THEME ? "Now playing: " + MenuMusic.nowPlaying()
			: MenuMusic.mode() == MenuMusic.Mode.MINECRAFT ? "Playing normal Minecraft menu music" : "Music muted";
		int lastCardBottom = cards.isEmpty() ? 80 : cards.getLast().getY() + CARD_H;
		g.centeredText(font, playing, width / 2, lastCardBottom + 6, Theme.ACCENT);
	}
}
