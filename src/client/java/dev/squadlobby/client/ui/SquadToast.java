package dev.squadlobby.client.ui;

import dev.squadlobby.client.skins.SkinFetcher;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.renderer.RenderPipelines;

import java.util.UUID;

/**
 * A Squadfall pop-up in the top-right corner (in the lobby and while you play): who it's from, a title
 * and one line of text. Pop-ups with the same token (e.g. one chat) update in place instead of stacking.
 */
public class SquadToast implements Toast {
	private static final int W = 200, H = 32;
	private final Object token;
	private Notify.Kind kind;
	private String title, text;
	private UUID face;
	private long shownAt = -1;
	private boolean changed;
	private Visibility wanted = Visibility.SHOW;

	public SquadToast(Object token, Notify.Kind kind, String title, String text, UUID face) {
		this.token = token;
		set(kind, title, text, face);
	}

	void set(Notify.Kind kind, String title, String text, UUID face) {
		this.kind = kind;
		this.title = title;
		this.text = text == null ? "" : text;
		this.face = face;
		this.changed = true;
	}

	@Override
	public Object getToken() {
		return token;
	}

	@Override
	public int width() {
		return W;
	}

	@Override
	public int height() {
		return H;
	}

	/** In the lobby, pop-ups start below the top bar so they never cover its buttons. */
	@Override
	public float yPos(int firstSlotIndex) {
		var mc = net.minecraft.client.Minecraft.getInstance();
		int top = mc.level == null && mc.gui.screen() instanceof dev.squadlobby.client.screen.LobbyScreen ? 30 : 2;
		return top + firstSlotIndex * (H + 2);
	}

	@Override
	public Visibility getWantedVisibility() {
		return wanted;
	}

	@Override
	public void update(ToastManager manager, long fullyVisibleForMs) {
		if (changed || shownAt < 0) { shownAt = fullyVisibleForMs; changed = false; }
		long show = (long) (kind.showMs * manager.getNotificationDisplayTimeMultiplier());
		wanted = fullyVisibleForMs - shownAt < show ? Visibility.SHOW : Visibility.HIDE;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, Font font, long fullyVisibleForMs) {
		int c = kind.color;
		Theme.round(g, 0, 0, W, H, 6, 0xF2181428, 0xF20C0A16);
		Theme.roundOutline(g, 0, 0, W, H, 6, (c & 0xFFFFFF) | 0xB0000000);
		g.fill(3, 5, 5, H - 5, c);
		// icon: the player's face, or a coloured badge with a symbol
		int ix = 9, iy = 6, is = 20;
		var skin = face == null ? null : SkinFetcher.get(face);
		if (skin != null) {
			g.blit(RenderPipelines.GUI_TEXTURED, skin.texture(), ix, iy, 8f, 8f, is, is, 8, 8, 64, 64);
			g.blit(RenderPipelines.GUI_TEXTURED, skin.texture(), ix, iy, 40f, 8f, is, is, 8, 8, 64, 64);
		} else {
			Theme.round(g, ix, iy, is, is, 5, c, Theme.shade(c, 0.6f));
			Theme.bigCenteredText(g, font, kind.icon, ix + is / 2 + 1, iy + 4, 1.5f, Theme.TEXT_DARK);
		}
		int tx = ix + is + 6, tw = W - tx - 6;
		g.text(font, Theme.trim(font, title, tw), tx, 6, (c & 0xFFFFFF) | 0xFF000000, true);
		g.text(font, Theme.trim(font, text, tw), tx, 18, 0xFFE8E4FF, false);
		// a thin timer bar along the bottom
		long show = Math.max(1, kind.showMs);
		float left = 1f - Math.min(1f, (fullyVisibleForMs - Math.max(0, shownAt)) / (float) show);
		int bw = (int) ((W - 12) * left);
		if (bw > 0) g.fill(6, H - 3, 6 + bw, H - 2, (c & 0xFFFFFF) | 0x90000000);
	}
}
