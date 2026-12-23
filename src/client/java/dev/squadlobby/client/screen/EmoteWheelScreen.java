package dev.squadlobby.client.screen;

import dev.squadlobby.client.party.PartyClient;
import dev.squadlobby.client.ui.Emotes;
import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * The emote wheel: the lobby stays visible (dimmed) behind a ring of emotes, 8 per page.
 * Point and click (or press 1-8), scroll or use the arrows for more, click the middle to stop.
 * B or Esc closes it. Your squad sees whatever you pick.
 */
public class EmoteWheelScreen extends Screen {
	private static final int KEY_B = 66, KEY_ESCAPE = 256, KEY_LEFT = 263, KEY_RIGHT = 262;
	private static final int PER_PAGE = 8;
	private static int page; // 0 = your wheel; reset each time the wheel opens

	private final LobbyScreen lobby;
	private int hovered = -2; // -1 = centre (stop), -2 = nothing, else slot on this page
	private long openedAt;

	/** Ring geometry, worked out once per size: {y, x0, x1, slot, edge}. */
	private final List<int[]> spans = new ArrayList<>();
	private int builtFor = -1;

	public EmoteWheelScreen(LobbyScreen lobby) {
		super(Component.literal("Emotes"));
		this.lobby = lobby;
	}

	/** Page 0 is your wheel (your 8 picks); the pages after it list every emote. */
	private static int pages() { return 1 + (Emotes.Emote.values().length + PER_PAGE - 1) / PER_PAGE; }

	private static Emotes.Emote at(int slot) {
		if (slot < 0 || slot >= PER_PAGE) return null;
		if (page == 0) {
			List<Emotes.Emote> w = Emotes.wheel();
			return slot < w.size() ? w.get(slot) : null;
		}
		int i = (page - 1) * PER_PAGE + slot;
		Emotes.Emote[] all = Emotes.Emote.values();
		return i < all.length ? all[i] : null;
	}

	@Override
	protected void init() {
		openedAt = System.currentTimeMillis();
		lobby.resize(width, height);
		page = 0;
		int r = outer();
		addRenderableWidget(new LobbyButton(cx() - r - 30, cy() - 10, 22, 20, Component.literal("<"), LobbyButton.Style.PANEL, b -> turn(-1)));
		addRenderableWidget(new LobbyButton(cx() + r + 8, cy() - 10, 22, 20, Component.literal(">"), LobbyButton.Style.PANEL, b -> turn(1)));
	}

	private void turn(int d) {
		page = (page + d + pages()) % pages();
	}

	private int cx() { return width / 2; }
	private int cy() { return height / 2 + 6; }
	private int outer() { return Math.max(60, Math.min(height / 2 - 20, 118)); }
	private int inner() { return Math.max(20, outer() * 3 / 10); }

	private int slotAt(double mx, double my) {
		double dx = mx - cx(), dy = my - cy();
		double d = Math.sqrt(dx * dx + dy * dy);
		if (d < inner()) return -1;
		if (d > outer() + 24) return -2;
		double a = Math.atan2(dy, dx) + Math.PI / 2 + Math.PI / PER_PAGE; // slot 0 at the top
		a = (a % (Math.PI * 2) + Math.PI * 2) % (Math.PI * 2);
		return (int) (a / (Math.PI * 2 / PER_PAGE)) % PER_PAGE;
	}

	private void buildRing() {
		int ro = outer(), ri = inner();
		int key = ro * 1000 + ri;
		if (key == builtFor) return;
		builtFor = key;
		spans.clear();
		int cx = cx(), cy = cy();
		for (int y = -ro; y <= ro; y++) {
			int x = -ro;
			while (x <= ro) {
				int d2 = x * x + y * y;
				if (d2 > ro * ro || d2 < ri * ri) { x++; continue; }
				int slot = slotAt(cx + x + 0.5, cy + y + 0.5);
				boolean edge = d2 > (ro - 2) * (ro - 2) || d2 < (ri + 2) * (ri + 2);
				int x2 = x;
				while (x2 + 1 <= ro) {
					int nd = (x2 + 1) * (x2 + 1) + y * y;
					if (nd > ro * ro || nd < ri * ri) break;
					boolean ne = nd > (ro - 2) * (ro - 2) || nd < (ri + 2) * (ri + 2);
					if (ne != edge || slotAt(cx + x2 + 1.5, cy + y + 0.5) != slot) break;
					x2++;
				}
				spans.add(new int[]{y, x, x2 + 1, slot, edge ? 1 : 0});
				x = x2 + 1;
			}
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		lobby.extractBackground(g, -1, -1, partialTick);
		lobby.extractRenderState(g, -1, -1, partialTick);
		float open = Math.min(1f, (System.currentTimeMillis() - openedAt) / 140f);
		g.fill(0, 0, width, height, ((int) (0x9C * open) << 24));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		buildRing();
		hovered = slotAt(mouseX, mouseY);
		int cx = cx(), cy = cy(), ro = outer(), ri = inner();
		String playing = PartyClient.myEmote();
		int accent = Theme.ACCENT & 0xFFFFFF;

		for (int[] sp : spans) {
			int slot = sp[3];
			Emotes.Emote e = at(slot);
			int col;
			if (sp[4] == 1) col = 0xE0000000 | accent;
			else if (e == null) col = 0xB00C0A18;
			else if (slot == hovered) col = 0xC8000000 | accent;
			else if (!Emotes.unlocked(e)) col = 0xB0080610;
			else if (e.id.equals(playing)) col = 0x90000000 | (Theme.ACTION & 0xFFFFFF);
			else col = (slot & 1) == 0 ? 0xD0141028 : 0xD01B1634;
			g.fill(cx + sp[1], cy + sp[0], cx + sp[2], cy + sp[0] + 1, col);
		}
		// spokes between slots
		for (int i = 0; i < PER_PAGE; i++) {
			double a = -Math.PI / 2 + (i + 0.5) * Math.PI * 2 / PER_PAGE;
			for (int r = ri + 2; r < ro - 2; r += 1) {
				int px = cx + (int) Math.round(Math.cos(a) * r), py = cy + (int) Math.round(Math.sin(a) * r);
				g.fill(px, py, px + 1, py + 1, 0x60000000 | accent);
			}
		}
		// labels
		for (int i = 0; i < PER_PAGE; i++) {
			Emotes.Emote e = at(i);
			if (e == null) continue;
			double a = -Math.PI / 2 + i * Math.PI * 2 / PER_PAGE;
			int rm = (ri + ro) / 2;
			int lx = cx + (int) (Math.cos(a) * rm), ly = cy + (int) (Math.sin(a) * rm);
			boolean hot = i == hovered;
			boolean open = Emotes.unlocked(e);
			int color = !open ? 0xFF6A6488 : hot ? Theme.TEXT_DARK : e.id.equals(playing) ? Theme.ACTION : Theme.TEXT;
			g.centeredText(font, e.label, lx, ly - 6, color);
			g.centeredText(font, open ? (i + 1) + (e.durationMs == 0 ? "  loop" : "") : Emotes.lockText(e), lx, ly + 4, !open ? 0xFFFFD54A : hot ? 0xFF2A2A2A : Theme.TEXT_DIM);
		}
		// centre: stop
		boolean stopHot = hovered == -1;
		for (int y = -ri + 3; y <= ri - 3; y++) {
			int half = (int) Math.sqrt(Math.max(0, (ri - 3) * (ri - 3) - y * y));
			g.fill(cx - half, cy + y, cx + half, cy + y + 1, stopHot ? 0xF0FF4D6D : 0xE0301020);
		}
		g.centeredText(font, "STOP", cx, cy - 4, Theme.TEXT);

		Theme.bigCenteredText(g, font, "EMOTES", cx, cy - ro - 18, 1.5f, Theme.ACCENT);
		g.centeredText(font, page == 0 ? "Your wheel  (change it in LOCKER > EMOTES)" : "All emotes  " + page + "/" + (pages() - 1), cx, cy - ro - 6, Theme.TEXT_DIM);
		g.centeredText(font, "Your squad sees your emotes  •  arrows for more  •  locked ones unlock as you level up", cx, Math.min(height - 11, cy + ro + 6), Theme.TEXT_DIM);
		super.extractRenderState(g, mouseX, mouseY, partialTick); // page arrows on top
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true; // arrows
		int s = slotAt(event.x(), event.y());
		if (s == -1) PartyClient.emote("");
		else if (s >= 0 && at(s) != null && !Emotes.unlocked(at(s))) { PartyClient.say(at(s).label + " " + Emotes.lockReason(at(s))); return true; }
		else if (s >= 0 && at(s) != null) PartyClient.emote(at(s).id);
		else if (s >= 0) return true; // empty slot: ignore
		onClose();
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (scrollY != 0) turn(scrollY > 0 ? -1 : 1);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == KEY_B || event.key() == KEY_ESCAPE) { onClose(); return true; }
		if (event.key() == KEY_LEFT) { turn(-1); return true; }
		if (event.key() == KEY_RIGHT) { turn(1); return true; }
		int k = event.key() - 49; // number keys 1-8
		if (k >= 0 && k < PER_PAGE && at(k) != null) { PartyClient.emote(at(k).id); onClose(); return true; }
		return super.keyPressed(event);
	}

	@Override
	public void tick() {
		lobby.tick(); // keep countdowns and squad updates running behind the wheel
		if (minecraft.gui.screen() == this && minecraft.level != null) onClose();
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(lobby);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
