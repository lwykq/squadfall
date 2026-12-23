package dev.squadlobby.client.screen;

import dev.squadlobby.client.SquadLobbyClient;
import dev.squadlobby.client.theme.LoadingScreens;
import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Locker > Loading Screens: pick a premade one, Random, Match my theme, or your own picture. */
public class LoadingScreenPicker extends Screen {
	private final Screen parent;
	private final List<LobbyButton> tiles = new ArrayList<>();
	private final List<LoadingScreens.Option> shown = new ArrayList<>();
	private int page;
	private int tickCount;
	private String previewing; // full-screen preview of this option, or null

	public LoadingScreenPicker(Screen parent) {
		super(Component.literal("Loading Screens"));
		this.parent = parent;
	}

	private int tileW() { return Math.max(80, Math.min(140, (width - 40 - 3 * 8) / 4)); }
	private int tileH() { return tileW() * 9 / 16 + 12; }

	@Override
	protected void init() {
		tiles.clear();
		shown.clear();
		List<LoadingScreens.Option> all = LoadingScreens.options();
		int tw = tileW(), th = tileH(), gap = 8;
		int cols = Math.max(1, (width - 40 + gap) / (tw + gap));
		int rows = Math.max(1, (height - 44 - 40 + gap) / (th + gap));
		int perPage = cols * rows;
		int pages = Math.max(1, (all.size() + perPage - 1) / perPage);
		page = Math.min(page, pages - 1);
		int left = (width - (cols * tw + (cols - 1) * gap)) / 2;
		String sel = LoadingScreens.selected();
		for (int i = 0; i < perPage; i++) {
			int idx = page * perPage + i;
			if (idx >= all.size()) break;
			LoadingScreens.Option o = all.get(idx);
			int x = left + (i % cols) * (tw + gap), y = 40 + (i / cols) * (th + gap);
			LobbyButton tile = new LobbyButton(x, y, tw, th, Component.empty(), LobbyButton.Style.PANEL, b -> {
				LoadingScreens.select(o.id());
				PartyClientSay("Loading screen: " + o.name());
				rebuildWidgets();
			}).selected(o.id().equals(sel));
			tiles.add(addRenderableWidget(tile));
			shown.add(o);
		}

		int bb = height - 28;
		addRenderableWidget(new LobbyButton(20, bb, 70, 20, Component.literal("< BACK"), LobbyButton.Style.PANEL, b -> onClose()));
		addRenderableWidget(new LobbyButton(96, bb, 80, 20, Component.literal("PREVIEW"), LobbyButton.Style.ACTION,
			b -> previewing = LoadingScreens.selected()).textScale(1f));
		addRenderableWidget(new LobbyButton(182, bb, 130, 20, Component.literal("ADD YOUR OWN PICTURE"), LobbyButton.Style.PANEL, b -> openFolder()));
		addRenderableWidget(new LobbyButton(318, bb, 60, 20, Component.literal("RELOAD"), LobbyButton.Style.PANEL, b -> {
			LoadingScreens.reload();
			rebuildWidgets();
		}));
		if (pages > 1) {
			LobbyButton prev = addRenderableWidget(new LobbyButton(width - 72, 12, 24, 20, Component.literal("<"), LobbyButton.Style.PANEL, b -> { page--; rebuildWidgets(); }));
			LobbyButton next = addRenderableWidget(new LobbyButton(width - 44, 12, 24, 20, Component.literal(">"), LobbyButton.Style.PANEL, b -> { page++; rebuildWidgets(); }));
			prev.active = page > 0;
			next.active = page < pages - 1;
		}
	}

	private static void PartyClientSay(String s) {
		dev.squadlobby.client.party.PartyClient.say(s);
	}

	private void openFolder() {
		try {
			java.nio.file.Files.createDirectories(LoadingScreens.folder());
			String path = LoadingScreens.folder().toAbsolutePath().toString();
			String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
			ProcessBuilder pb = os.contains("win") ? new ProcessBuilder("explorer.exe", path)
				: os.contains("mac") ? new ProcessBuilder("open", path)
				: new ProcessBuilder("xdg-open", path);
			pb.start();
		} catch (Exception e) {
			SquadLobbyClient.LOGGER.warn("Could not open loading screens folder", e);
		}
	}

	@Override
	public void tick() {
		tickCount++;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (previewing != null) { previewing = null; return true; }
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (previewing != null) { previewing = null; return true; }
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		if (previewing != null) {
			LoadingScreens.drawFull(g, this, width, height);
			return;
		}
		Theme.background(g, width, height, tickCount + partialTick);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		if (previewing != null) {
			extractBackground(g, mouseX, mouseY, partialTick);
			g.centeredText(font, "Preview  -  click anywhere to go back", width / 2, 10, 0xFFFFFFFF);
			return;
		}
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		Theme.bigText(g, font, "LOADING SCREENS", 20, 12, 2f, Theme.TEXT);
		float time = tickCount + partialTick;
		String sel = LoadingScreens.selected();
		for (int i = 0; i < tiles.size(); i++) {
			LobbyButton tile = tiles.get(i);
			LoadingScreens.Option o = shown.get(i);
			int x = tile.getX() + 3, y = tile.getY() + 3, w = tile.getWidth() - 6, h = tile.getHeight() - 16;
			// live thumbnail: draw the picture at full-screen size, scaled down into the tile
			g.enableScissor(x, y, x + w, y + h);
			g.pose().pushMatrix();
			g.pose().translate(x, y);
			g.pose().scale(w / (float) width, h / (float) height);
			if (o.id().equals("random")) {
				g.fillGradient(0, 0, width, height, 0xFF3A1F6E, 0xFF12082A);
			} else {
				LoadingScreens.drawPicture(g, o.id(), width, height, time);
			}
			g.pose().popMatrix();
			g.disableScissor();
			if (o.id().equals("random")) Theme.bigCenteredText(g, font, "?", x + w / 2, y + h / 2 - 8, 2f, Theme.ACCENT);
			if (o.id().equals(sel)) {
				Theme.round(g, x + w - 44, y + 3, 41, 11, 4, Theme.ACTION, Theme.ACTION_DARK);
				g.centeredText(font, "IN USE", x + w - 23, y + 5, Theme.TEXT_DARK);
			}
			String label = Theme.trim(font, o.name() + (o.custom() ? " (yours)" : ""), tile.getWidth() - 6);
			g.centeredText(font, label, tile.getX() + tile.getWidth() / 2, tile.getY() + tile.getHeight() - 11, Theme.TEXT);
		}
		String hint = "Your own: put PNG or JPG pictures in .minecraft/squadlobby/loading_screens, then RELOAD.";
		g.text(font, Theme.trim(font, hint, width - 40), 20, height - 40, Theme.TEXT_DIM, false);
	}
}
