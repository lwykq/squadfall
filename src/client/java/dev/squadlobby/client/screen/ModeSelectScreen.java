package dev.squadlobby.client.screen;

import dev.squadlobby.client.modes.ServerModes;
import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Grid of mode cards, one per server in your Multiplayer list, with the server's own name and icon. */
public class ModeSelectScreen extends Screen {
	private static final int CARD_W = 180, CARD_H = 58, GAP = 8;

	private final Screen parent;
	private final List<LobbyButton> cards = new ArrayList<>();
	private final List<ServerModes.Mode> shown = new ArrayList<>();
	private final List<ServerModes.World> shownWorlds = new ArrayList<>();
	private int page;
	private int tickCount;
	private static boolean worldsTab;
	private int worldCount = -1;

	public ModeSelectScreen(Screen parent) {
		this(parent, worldsTab);
	}

	public ModeSelectScreen(Screen parent, boolean worlds) {
		super(Component.literal("Select Mode"));
		this.parent = parent;
		worldsTab = worlds;
		if (worlds) ServerModes.refreshWorlds();
	}

	@Override
	protected void init() {
		ServerModes.refresh(false);
		cards.clear();
		shown.clear();
		shownWorlds.clear();
		// SERVERS | WORLDS
		addRenderableWidget(new LobbyButton(width - 20 - 132, 12, 64, 18, Component.literal("SERVERS"), LobbyButton.Style.TAB, b -> {
			worldsTab = false; page = 0; rebuildWidgets();
		}).selected(!worldsTab));
		addRenderableWidget(new LobbyButton(width - 20 - 64, 12, 64, 18, Component.literal("WORLDS"), LobbyButton.Style.TAB, b -> {
			worldsTab = true; page = 0; ServerModes.refreshWorlds(); rebuildWidgets();
		}).selected(worldsTab));
		if (worldsTab) { initWorlds(); return; }

		int cols = Math.max(1, (width - 40 + GAP) / (CARD_W + GAP));
		int rows = Math.max(1, (height - 40 - 50 + GAP) / (CARD_H + GAP));
		int perPage = cols * rows;
		List<ServerModes.Mode> modes = ServerModes.all();
		int pages = Math.max(1, (modes.size() + perPage - 1) / perPage);
		page = Math.min(page, pages - 1);

		int gridW = cols * CARD_W + (cols - 1) * GAP;
		int startX = (width - gridW) / 2;
		int startY = 40;
		ServerModes.Mode selected = ServerModes.selected();

		for (int i = 0; i < perPage; i++) {
			int idx = page * perPage + i;
			if (idx >= modes.size()) break;
			ServerModes.Mode mode = modes.get(idx);
			int cx = startX + (i % cols) * (CARD_W + GAP);
			int cy = startY + (i / cols) * (CARD_H + GAP);
			LobbyButton card = new LobbyButton(cx, cy, CARD_W, CARD_H, Component.empty(), LobbyButton.Style.PANEL, b -> {
				ServerModes.select(mode);
				onClose();
			}).selected(mode.data.ip.equals(ServerModes.selectedIp()));
			cards.add(addRenderableWidget(card));
			shown.add(mode);
		}

		int by = height - 30;
		addRenderableWidget(new LobbyButton(20, by, 80, 20, Component.literal("< BACK"), LobbyButton.Style.PANEL, b -> onClose()));
		if (minecraft.level == null) // (in a game, Minecraft's server list would connect you without leaving first)
			addRenderableWidget(new LobbyButton(width - 140, by, 120, 20, Component.literal("MANAGE SERVERS"), LobbyButton.Style.PANEL,
				b -> minecraft.gui.setScreen(new JoinMultiplayerScreen(this))));
		addRenderableWidget(new LobbyButton(width - 210, by, 60, 20, Component.literal("REFRESH"), LobbyButton.Style.PANEL, b -> {
			ServerModes.refresh(true);
			rebuildWidgets();
		}));
		if (pages > 1) {
			LobbyButton prev = addRenderableWidget(new LobbyButton(106, by, 24, 20, Component.literal("<"), LobbyButton.Style.PANEL, b -> { page--; rebuildWidgets(); }));
			LobbyButton next = addRenderableWidget(new LobbyButton(134, by, 24, 20, Component.literal(">"), LobbyButton.Style.PANEL, b -> { page++; rebuildWidgets(); }));
			prev.active = page > 0;
			next.active = page < pages - 1;
		}
	}

	private void initWorlds() {
		int cols = Math.max(1, (width - 40 + GAP) / (CARD_W + GAP));
		int rows = Math.max(1, (height - 40 - 64 + GAP) / (CARD_H + GAP));
		int perPage = cols * rows;
		List<ServerModes.World> worlds = ServerModes.worlds();
		worldCount = worlds.size();
		int pages = Math.max(1, (worlds.size() + perPage - 1) / perPage);
		page = Math.min(page, pages - 1);
		int gridW = cols * CARD_W + (cols - 1) * GAP;
		int startX = (width - gridW) / 2;
		String sel = ServerModes.selectedIp();
		for (int i = 0; i < perPage; i++) {
			int idx = page * perPage + i;
			if (idx >= worlds.size()) break;
			ServerModes.World w = worlds.get(idx);
			int cx = startX + (i % cols) * (CARD_W + GAP);
			int cy = 40 + (i / cols) * (CARD_H + GAP);
			LobbyButton card = new LobbyButton(cx, cy, CARD_W, CARD_H, Component.empty(), LobbyButton.Style.PANEL, b -> {
				dev.squadlobby.client.party.PartyClient.State st = dev.squadlobby.client.party.PartyClient.state();
				if (st.inSquad() && !st.canLead()) { dev.squadlobby.client.party.PartyClient.say("Your squad leader picks the mode"); return; }
				ServerModes.selectWorld(w);
				onClose();
			}).selected(("world:" + w.id()).equals(sel));
			cards.add(addRenderableWidget(card));
			shownWorlds.add(w);
		}
		int by = height - 30;
		addRenderableWidget(new LobbyButton(20, by, 80, 20, Component.literal("< BACK"), LobbyButton.Style.PANEL, b -> onClose()));
		if (minecraft.level == null) { // (in a game these would open a world without leaving the current one)
			addRenderableWidget(new LobbyButton(width - 120, by, 100, 20, Component.literal("CREATE WORLD"), LobbyButton.Style.ACTION,
				b -> net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.openFresh(minecraft, () -> minecraft.gui.setScreen(this))).textScale(1f));
			addRenderableWidget(new LobbyButton(width - 210, by, 86, 20, Component.literal("ALL WORLDS"), LobbyButton.Style.PANEL,
				b -> minecraft.gui.setScreen(new net.minecraft.client.gui.screens.worldselection.SelectWorldScreen(this))))
				.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Minecraft's world list: edit, back up, delete, play now")));
		}
		if (pages > 1) {
			LobbyButton prev = addRenderableWidget(new LobbyButton(106, by, 24, 20, Component.literal("<"), LobbyButton.Style.PANEL, b -> { page--; rebuildWidgets(); }));
			LobbyButton next = addRenderableWidget(new LobbyButton(134, by, 24, 20, Component.literal(">"), LobbyButton.Style.PANEL, b -> { page++; rebuildWidgets(); }));
			prev.active = page > 0;
			next.active = page < pages - 1;
		}
	}

	@Override
	public void tick() {
		tickCount++;
		ServerModes.tick();
		if (worldsTab && worldCount != ServerModes.worlds().size()) rebuildWidgets(); // worlds finished loading
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		Theme.background(g, width, height, tickCount + partialTick);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		Theme.bigText(g, font, "SELECT MODE", 20, 12, 2f, Theme.TEXT);
		if (worldsTab) { renderWorlds(g); return; }

		if (shown.isEmpty()) {
			g.centeredText(font, "Your server list is empty.", width / 2, height / 2 - 10, Theme.TEXT);
			g.centeredText(font, "Click MANAGE SERVERS to add the servers you play on.", width / 2, height / 2 + 4, Theme.TEXT_DIM);
		}

		for (int i = 0; i < cards.size(); i++) {
			LobbyButton card = cards.get(i);
			ServerModes.Mode mode = shown.get(i);
			int x = card.getX(), y = card.getY();
			LobbyScreen.drawIcon(g, mode, x + 7, y + 7, 44);
			int tx = x + 58, tw = CARD_W - 62;
			g.text(font, Theme.trim(font, mode.data.name, tw), tx, y + 7, Theme.TEXT, true);
			if (mode.data.motd != null) {
				// MOTDs are laid out for a wide list, so keep their own lines and shrink each to fit
				var lines = font.split(mode.data.motd, 10_000);
				g.enableScissor(tx, y + 17, tx + tw, y + 41);
				for (int l = 0; l < Math.min(2, lines.size()); l++) {
					int lw = Math.max(1, font.width(lines.get(l)));
					float s = Math.min(1f, (float) tw / lw);
					g.pose().pushMatrix();
					g.pose().translate(tx, y + 19 + l * 10);
					g.pose().scale(s, s);
					g.text(font, lines.get(l), 0, 0, Theme.TEXT_DIM, false);
					g.pose().popMatrix();
				}
				g.disableScissor();
			}
			g.text(font, LobbyScreen.statusLine(mode.data), tx, y + CARD_H - 12, LobbyScreen.statusColor(mode.data), false);
		}
	}

	private void renderWorlds(GuiGraphicsExtractor g) {
		if (shownWorlds.isEmpty()) {
			g.centeredText(font, ServerModes.worldsLoading() ? "Loading your worlds..." : "No worlds yet.", width / 2, height / 2 - 10, Theme.TEXT);
			if (!ServerModes.worldsLoading()) g.centeredText(font, "Click CREATE WORLD to make one.", width / 2, height / 2 + 4, Theme.TEXT_DIM);
		}
		for (int i = 0; i < shownWorlds.size() && i < cards.size(); i++) {
			LobbyButton card = cards.get(i);
			ServerModes.World w = shownWorlds.get(i);
			int x = card.getX(), y = card.getY();
			Theme.round(g, x + 7, y + 7, 44, 44, 6, 0xFF5CB84A, 0xFF6B4A2A); // grass block-ish icon
			g.fill(x + 7, y + 21, x + 51, y + 23, 0xFF4A9A3A);
			Theme.bigCenteredText(g, font, w.name().isEmpty() ? "?" : w.name().substring(0, 1).toUpperCase(), x + 29, y + 22, 2f, Theme.TEXT);
			int tx = x + 58, tw = CARD_W - 62;
			g.text(font, Theme.trim(font, w.name(), tw), tx, y + 7, Theme.TEXT, true);
			g.text(font, Theme.trim(font, w.info(), tw), tx, y + 19, Theme.TEXT_DIM, false);
			String when = w.lastPlayed() <= 0 ? "Never played" : "Played " + java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy")
				.format(java.time.Instant.ofEpochMilli(w.lastPlayed()).atZone(java.time.ZoneId.systemDefault()));
			g.text(font, Theme.trim(font, when, tw), tx, y + CARD_H - 12, Theme.ACTION, false);
		}
		g.centeredText(font, "Pick a world, then READY. Your squad joins you if they're on the same Wi-Fi/network.", width / 2, height - 46, Theme.TEXT_DIM);
	}
}