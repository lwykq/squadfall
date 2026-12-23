package dev.squadlobby.client.screen;

import dev.squadlobby.client.skins.SkinLibrary;
import dev.squadlobby.client.ui.Emotes;
import dev.squadlobby.client.ui.LobbyAvatar;
import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Locker > Emotes: every emote on the left (click one to preview it on your character),
 * your 8 wheel slots along the bottom (click a slot to put the previewed emote there).
 */
public class EmoteLockerScreen extends Screen {
	private final Screen parent;
	private Emotes.Emote preview = Emotes.Emote.values()[0];
	private long previewStart = System.currentTimeMillis();
	private int page;
	private int tickCount;
	private String status = "";
	private String pageLabel = "";
	private int pageLabelY;

	public EmoteLockerScreen(Screen parent) {
		super(Component.literal("Emotes"));
		this.parent = parent;
	}

	private int previewW() { return Math.min(150, width / 3); }

	@Override
	protected void init() {
		int pw = previewW();
		int px = width - pw - 16;

		// ---- all emotes (grid, left) ----
		Emotes.Emote[] all = Emotes.Emote.values();
		int gridL = 16, gridT = 40, gridR = px - 12;
		int bw = 74, bh = 16, gap = 3;
		int cols = Math.max(1, (gridR - gridL + gap) / (bw + gap));
		int rows = Math.max(1, (height - 112 - gridT + gap) / (bh + gap));
		int perPage = cols * rows;
		int pages = Math.max(1, (all.length + perPage - 1) / perPage);
		page = Math.min(page, pages - 1);
		List<Emotes.Emote> wheel = Emotes.wheel();
		for (int i = 0; i < perPage; i++) {
			int idx = page * perPage + i;
			if (idx >= all.length) break;
			Emotes.Emote e = all[idx];
			int x = gridL + (i % cols) * (bw + gap), y = gridT + (i / cols) * (bh + gap);
			boolean open = Emotes.unlocked(e);
			String label = open ? (wheel.contains(e) ? "★ " : "") + e.label : Emotes.lockText(e) + " " + e.label;
			LobbyButton btn = addRenderableWidget(new LobbyButton(x, y, bw, bh, Component.literal(label), LobbyButton.Style.PANEL, b -> {
				preview = e;
				previewStart = System.currentTimeMillis();
				status = open ? "Now click one of your wheel slots below to put " + e.label + " there"
					: e.label + " " + Emotes.lockReason(e) + " - preview only";
				rebuildWidgets();
			}).selected(e == preview));
			if (!open) btn.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("It " + Emotes.lockReason(e) + ". Click to preview it.")));
		}
		if (pages > 1) {
			int ay = gridT + rows * (bh + gap) + 2;
			LobbyButton prev = addRenderableWidget(new LobbyButton(gridL, ay, 24, 14, Component.literal("<"), LobbyButton.Style.PANEL, b -> { page--; rebuildWidgets(); }));
			LobbyButton next = addRenderableWidget(new LobbyButton(gridL + 28, ay, 24, 14, Component.literal(">"), LobbyButton.Style.PANEL, b -> { page++; rebuildWidgets(); }));
			pageLabel = "Page " + (page + 1) + "/" + pages;
			pageLabelY = ay + 3;
			prev.active = page > 0;
			next.active = page < pages - 1;
		}

		// ---- preview (right) ----
		int ph = height - 40 - 70;
		LobbyAvatar avatar = LobbyAvatar.create((int) (ph * 0.75f), ph, SkinLibrary.lobbySkin());
		if (avatar != null) {
			avatar.emote(() -> preview.id, () -> {
				// one-shot emotes replay so you can keep watching them
				long t = System.currentTimeMillis() - previewStart;
				if (preview.durationMs > 0 && t > preview.durationMs + 600) previewStart = System.currentTimeMillis();
				return previewStart;
			}).facing(18f);
			addRenderableWidget(avatar).setPosition(px + pw / 2 - (int) (ph * 0.75f) / 2, 40);
		}

		// ---- your wheel: 8 slots (bottom) ----
		int slotW = Math.max(40, Math.min(74, (width - 32 - 7 * 4) / 8));
		int sx = (width - (8 * slotW + 7 * 4)) / 2, sy = height - 52;
		for (int i = 0; i < 8; i++) {
			int slot = i;
			if (i >= wheel.size()) break;
			Emotes.Emote e = wheel.get(i);
			addRenderableWidget(new LobbyButton(sx + i * (slotW + 4), sy, slotW, 20, Component.literal((i + 1) + ". " + e.label), LobbyButton.Style.PANEL, b -> {
				if (!Emotes.unlocked(preview)) { status = preview.label + " " + Emotes.lockReason(preview); return; }
				Emotes.setWheelSlot(slot, preview);
				status = preview.label + " is now in slot " + (slot + 1) + " of your wheel";
				rebuildWidgets();
			}).selected(e == preview)).setTooltip(net.minecraft.client.gui.components.Tooltip.create(
				Component.literal("Put " + preview.label + " in slot " + (i + 1))));
		}

		addRenderableWidget(new LobbyButton(16, height - 26, 70, 18, Component.literal("< BACK"), LobbyButton.Style.PANEL, b -> onClose()));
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
		int pw = previewW();
		Theme.panel(g, width - pw - 22, 34, pw + 12, height - 34 - 66, false);
		Theme.panel(g, 10, height - 62, width - 20, 32, false);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		Theme.bigText(g, font, "EMOTES", 16, 12, 2f, Theme.TEXT);
		g.text(font, Emotes.Emote.values().length + " emotes  •  ★ = on your wheel  •  LV = unlocks with the Squadfall Pass", 16 + font.width("EMOTES") * 2 + 10, 18, Theme.TEXT_DIM, false);
		if (!pageLabel.isEmpty()) g.text(font, pageLabel, 74, pageLabelY, Theme.TEXT_DIM, false);
		int pw = previewW(), px = width - pw - 16;
		g.centeredText(font, preview.label + (preview.durationMs == 0 ? "  (loops)" : ""), px + pw / 2, 38, Theme.ACCENT);
		g.text(font, "YOUR WHEEL (the EMOTE button in the lobby)", 16, height - 60, Theme.ACCENT, false);
		if (!status.isEmpty()) g.text(font, Theme.trim(font, status, width - 120), 94, height - 21, Theme.ACTION, false);
	}
}
