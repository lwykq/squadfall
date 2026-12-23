package dev.squadlobby.client.screen;

import dev.squadlobby.client.LobbyConfig;
import dev.squadlobby.client.SquadLobbyClient;
import dev.squadlobby.client.skins.SkinLibrary;
import dev.squadlobby.client.skins.SkinUploader;
import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Locker: browse skins on the left, big rotating preview on the right, Equip to put it on your account. */
public class LockerScreen extends Screen {
	private static final int TILE = 44, GAP = 6;

	private final Screen parent;
	private final List<LobbyButton> tiles = new ArrayList<>();
	private final List<SkinLibrary.Entry> shown = new ArrayList<>();
	private SkinLibrary.Entry selected;
	private PlayerModelType model = PlayerModelType.WIDE;
	private int page;
	private int tickCount;
	private String status = "";
	private int statusColor = Theme.TEXT_DIM;
	private boolean uploading;
	private LobbyButton equipButton;
	private boolean initialised;

	public LockerScreen(Screen parent) {
		super(Component.literal("Locker"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		tiles.clear();
		shown.clear();
		SkinLibrary.refreshOutfits();
		List<SkinLibrary.Entry> all = SkinLibrary.all();
		if (selected == null && !initialised) {
			selected = SkinLibrary.byKey(LobbyConfig.get("equippedSkin", ""));
			if (selected != null) model = "slim".equals(LobbyConfig.get("equippedModel", "wide")) ? PlayerModelType.SLIM : PlayerModelType.WIDE;
		}
		initialised = true;

		// ---- preview (right side) ----
		int previewW = Math.min(160, width / 3);
		int previewX = width - previewW - 20;
		// panel spans y 38..height-36; bottom of it holds: name, Classic/Slim, Equip
		int by = height - 36 - 6 - 30 - 4 - 18;
		int previewH = Math.max(40, by - 14 - 44);
		int pw = (int) (previewH * 0.55f);
		pw = (int) (previewH * 0.75f);
		var lobbySkin = SkinLibrary.lobbySkin();
		dev.squadlobby.client.ui.LobbyAvatar preview = dev.squadlobby.client.ui.LobbyAvatar.create(pw, previewH,
			() -> {
				if (selected == null || selected.key.equals(LobbyConfig.get("equippedSkin", ""))) return lobbySkin.get();
				boolean gear = !dev.squadlobby.client.skins.Gear.hatId().isEmpty() || !dev.squadlobby.client.skins.Gear.backId().isEmpty();
				var geared = gear ? SkinLibrary.preview(selected.key, dev.squadlobby.client.skins.Gear.hatId(), dev.squadlobby.client.skins.Gear.backId()) : null;
				return geared != null ? geared : selected.skin(model);
			});
		if (preview != null) addRenderableWidget(preview.facing(24f)).setPosition(previewX + previewW / 2 - pw / 2, 44);

		// ---- top: your real skin / loading screens ----
		boolean usingReal = LobbyConfig.get("equippedSkin", null) == null;
		addRenderableWidget(new LobbyButton(110, 12, 92, 16, Component.literal(usingReal ? "MY SKIN (ON)" : "USE MY SKIN"), LobbyButton.Style.PANEL, b -> {
			LobbyConfig.set("equippedSkin", null);
			LobbyConfig.set("equippedModel", null);
			selected = null;
			setStatus("Using your normal Minecraft skin again.", Theme.ACTION);
			rebuildWidgets();
		}).selected(usingReal)).setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Go back to the skin on your Minecraft account")));
		addRenderableWidget(new LobbyButton(206, 12, 74, 16, Component.literal("LOADING"), LobbyButton.Style.ACTION,
			b -> minecraft.gui.setScreen(new LoadingScreenPicker(this))).textScale(1f))
			.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Pick your loading screens")));
		addRenderableWidget(new LobbyButton(284, 12, 54, 16, Component.literal("EMOTES"), LobbyButton.Style.ACTION,
			b -> minecraft.gui.setScreen(new EmoteLockerScreen(this))).textScale(1f));
		addRenderableWidget(new LobbyButton(342, 12, 78, 16, Component.literal("HATS & BACK"), LobbyButton.Style.ACTION,
			b -> minecraft.gui.setScreen(new GearScreen(this))).textScale(1f));

		int half = (previewW - 4) / 2;
		addRenderableWidget(new LobbyButton(previewX, by, half, 18, Component.literal("CLASSIC"), LobbyButton.Style.TAB, b -> { model = PlayerModelType.WIDE; rebuildWidgets(); })
			.selected(model == PlayerModelType.WIDE));
		addRenderableWidget(new LobbyButton(previewX + half + 4, by, half, 18, Component.literal("SLIM"), LobbyButton.Style.TAB, b -> { model = PlayerModelType.SLIM; rebuildWidgets(); })
			.selected(model == PlayerModelType.SLIM));
		boolean locked = selected != null && selected.locked();
		boolean shop = locked && selected.shopOnly();
		equipButton = addRenderableWidget(new LobbyButton(previewX, by + 24, previewW, 30,
			Component.literal(uploading ? "SAVING..." : shop ? "GET IT IN THE SHOP" : locked ? "UNLOCKS AT LV " + selected.level : "EQUIP"),
			LobbyButton.Style.ACTION, b -> { if (shop) minecraft.gui.setScreen(new ShopScreen(this)); else equip(); }).textScale(locked ? 1f : 1.5f));
		equipButton.active = selected != null && !uploading && (!locked || shop);

		// ---- skin grid (left side) ----
		int gridLeft = 20, gridTop = 44;
		int gridW = previewX - gridLeft - 20;
		int cols = Math.max(1, (gridW + GAP) / (TILE + GAP));
		int rows = Math.max(1, (height - gridTop - 62 + GAP) / (TILE + 12 + GAP));
		int perPage = cols * rows;
		int pages = Math.max(1, (all.size() + perPage - 1) / perPage);
		page = Math.min(page, pages - 1);
		for (int i = 0; i < perPage; i++) {
			int idx = page * perPage + i;
			if (idx >= all.size()) break;
			SkinLibrary.Entry entry = all.get(idx);
			int tx = gridLeft + (i % cols) * (TILE + GAP);
			int ty = gridTop + (i / cols) * (TILE + 12 + GAP);
			LobbyButton tile = new LobbyButton(tx, ty, TILE, TILE + 12, Component.empty(), LobbyButton.Style.PANEL, b -> {
				selected = entry;
				model = entry.defaultModel();
				status = "";
				rebuildWidgets();
			}).selected(entry == selected);
			tiles.add(addRenderableWidget(tile));
			shown.add(entry);
		}

		// ---- bottom bar ----
		int bb = height - 30;
		addRenderableWidget(new LobbyButton(20, bb, 60, 20, Component.literal("< BACK"), LobbyButton.Style.PANEL, b -> onClose()));
		addRenderableWidget(new LobbyButton(84, bb, 78, 20, Component.literal("SKINS FOLDER"), LobbyButton.Style.PANEL, b -> openSkinsFolder()).textScale(1f))
			.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Open the folder for your own skin PNGs")));
		addRenderableWidget(new LobbyButton(166, bb, 48, 20, Component.literal("RELOAD"), LobbyButton.Style.PANEL, b -> {
			SkinLibrary.reload();
			selected = null;
			rebuildWidgets();
		}).textScale(1f));
		if (pages > 1) {
			LobbyButton prev = addRenderableWidget(new LobbyButton(218, bb, 22, 20, Component.literal("<"), LobbyButton.Style.PANEL, b -> { page--; rebuildWidgets(); }));
			LobbyButton next = addRenderableWidget(new LobbyButton(242, bb, 22, 20, Component.literal(">"), LobbyButton.Style.PANEL, b -> { page++; rebuildWidgets(); }));
			prev.active = page > 0;
			next.active = page < pages - 1;
		}
		int lx = Math.max(268, previewX);
		addRenderableWidget(new LobbyButton(lx, bb, width - 20 - lx, 20, Component.literal("LOADOUTS"), LobbyButton.Style.ACTION,
			b -> minecraft.gui.setScreen(new LoadoutScreen(this))).textScale(1f))
			.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Save your whole look in a slot and switch with one click")));
	}

	private void equip() {
		if (selected == null || uploading || selected.locked()) return;
		SkinLibrary.Entry entry = selected;
		PlayerModelType m = model;
		byte[] png;
		try {
			png = entry.pngBytes(m);
		} catch (Exception e) {
			setStatus("Couldn't read that skin file.", Theme.DANGER);
			return;
		}
		uploading = true;
		setStatus("Saving skin to your account...", Theme.TEXT_DIM);
		rebuildWidgets();
		// show it in the lobby and to your squad right away, then try saving it to your account too
		LobbyConfig.set("equippedSkin", entry.key);
		LobbyConfig.set("equippedModel", m == PlayerModelType.SLIM ? "slim" : "wide");
		SkinLibrary.gearChanged();
		var withGear = SkinLibrary.currentForSquad(); // includes your hat / back item
		if (withGear != null) png = withGear.png();
		dev.squadlobby.client.party.PartyClient.shareSkin(png, m == PlayerModelType.SLIM);
		dev.squadlobby.client.Progression.event("skin", 1);
		SkinUploader.upload(png, m == PlayerModelType.SLIM).thenAccept(error -> minecraft.execute(() -> {
			uploading = false;
			if (error == null) {
				LobbyConfig.set("equippedSkin", entry.key);
				LobbyConfig.set("equippedModel", m == PlayerModelType.SLIM ? "slim" : "wide");
				setStatus("Equipped! You wear it in-game now, and on servers you join.", Theme.ACTION);
			} else {
				setStatus("Showing in the lobby, your squad and your game. Account save failed: " + error, 0xFFFFB347);
			}
			rebuildWidgets();
		}));
	}

	private void setStatus(String s, int color) {
		status = s;
		statusColor = color;
	}

	private void openSkinsFolder() {
		try {
			String path = LobbyConfig.skinsDir().toAbsolutePath().toString();
			String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
			ProcessBuilder pb = os.contains("win") ? new ProcessBuilder("explorer.exe", path)
				: os.contains("mac") ? new ProcessBuilder("open", path)
				: new ProcessBuilder("xdg-open", path);
			pb.start();
		} catch (Exception e) {
			SquadLobbyClient.LOGGER.warn("Could not open skins folder", e);
			setStatus("Folder: " + LobbyConfig.skinsDir().toAbsolutePath(), Theme.TEXT_DIM);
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
		int previewW = Math.min(160, width / 3);
		int previewX = width - previewW - 20;
		Theme.panel(g, previewX - 6, 38, previewW + 12, height - 38 - 36, false);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		Theme.bigText(g, font, "LOCKER", 20, 12, 2f, Theme.TEXT);

		for (int i = 0; i < tiles.size(); i++) {
			LobbyButton tile = tiles.get(i);
			SkinLibrary.Entry entry = shown.get(i);
			Identifier tex = entry.texture(entry.defaultModel());
			int fx = tile.getX() + (TILE - 32) / 2, fy = tile.getY() + 4;
			// face + hat layer from the skin texture
			g.blit(RenderPipelines.GUI_TEXTURED, tex, fx, fy, 8f, 8f, 32, 32, 8, 8, 64, 64);
			g.blit(RenderPipelines.GUI_TEXTURED, tex, fx, fy, 40f, 8f, 32, 32, 8, 8, 64, 64);
			g.centeredText(font, Theme.trim(font, entry.name, TILE - 2), tile.getX() + TILE / 2, tile.getY() + TILE - 2, entry.isOutfit() ? 0xFFFFD54A : Theme.TEXT);
			if (entry.locked()) { // Squadfall Pass outfit you haven't reached yet
				g.fill(fx, fy, fx + 32, fy + 32, 0xA0000000);
				g.centeredText(font, entry.shopOnly() ? "SHOP" : "LV " + entry.level, tile.getX() + TILE / 2, fy + 12, 0xFFFFD54A);
			}
		}

		int previewW = Math.min(160, width / 3);
		int previewX = width - previewW - 20;
		int by = height - 36 - 6 - 30 - 4 - 18;
		if (selected != null) {
			g.centeredText(font, selected.name + (selected.isOutfit() ? (selected.shopOnly() ? " (shop outfit)" : " (pass outfit)") : selected.builtin ? "" : " (custom)"), previewX + previewW / 2, by - 12, Theme.TEXT);
		} else {
			g.centeredText(font, "Your Minecraft skin", previewX + previewW / 2, by - 12, Theme.TEXT);
		}
		// status / hint line above the bottom bar, kept to the grid's width
		int textW = previewX - 20 - 26;
		String line = !status.isEmpty() ? status : "Add your own: drop 64x64 skin PNGs in the skins folder, then RELOAD.";
		int color = !status.isEmpty() ? statusColor : Theme.TEXT_DIM;
		g.textWithWordWrap(font, Component.literal(line), 20, height - 54, textW, color, false);
	}
}
