package dev.squadlobby.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/**
 * Lobby-style button. Styles: TAB (top bar), PANEL (glassy dark), ACTION (big bright), DANGER (red).
 * Corners are clipped, hovering eases in a highlight, and big buttons get a light sweep across them.
 */
public class LobbyButton extends AbstractButton {
	public enum Style { TAB, PANEL, ACTION, DANGER }

	private final Style style;
	private final Consumer<LobbyButton> onPress;
	private boolean selected;
	private float textScale = 1f;
	private float hover;      // 0..1, eased
	private long lastFrame;

	public LobbyButton(int x, int y, int w, int h, Component label, Style style, Consumer<LobbyButton> onPress) {
		super(x, y, w, h, label);
		this.style = style;
		this.onPress = onPress;
		if (style == Style.ACTION) textScale = 2f;
	}

	public LobbyButton selected(boolean selected) { this.selected = selected; return this; }
	public LobbyButton textScale(float s) { this.textScale = s; return this; }

	@Override
	public void onPress(InputWithModifiers input) {
		onPress.accept(this);
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		Font font = Minecraft.getInstance().font;
		int x = getX(), y = getY(), w = getWidth(), h = getHeight();
		boolean hot = isHoveredOrFocused() && active;
		long now = System.currentTimeMillis();
		float dt = lastFrame == 0 ? 0 : Math.min(0.1f, (now - lastFrame) / 1000f);
		lastFrame = now;
		hover += ((hot ? 1f : 0f) - hover) * Math.min(1f, dt * 14f);
		int textColor = Theme.TEXT;
		int r = Math.max(2, Math.min(6, h / 3)); // rounded corners, softer on bigger buttons

		switch (style) {
			case TAB -> {
				if (hover > 0.02f) Theme.round(g, x + 1, y + 3, w - 2, h - 6, 4, alpha(0x22, hover) | 0xFFFFFF, alpha(0x14, hover) | 0xFFFFFF);
				float line = selected ? 1f : hover * 0.6f;
				if (line > 0.02f) { // pill underline that grows from the middle
					int lw = Math.max(4, (int) ((w - 12) * line));
					Theme.round(g, x + w / 2 - lw / 2, y + h - 3, lw, 2, 1, Theme.ACCENT, Theme.ACCENT);
				}
				textColor = selected || hot ? Theme.TEXT : Theme.TEXT_DIM;
			}
			case PANEL -> {
				int base = selected ? Theme.PANEL_HOVER : Theme.PANEL;
				Theme.round(g, x, y, w, h, r, base, darken(base));
				if (hover > 0.02f) Theme.round(g, x, y, w, h, r, alpha(0x30, hover) | (Theme.ACCENT & 0xFFFFFF), alpha(0x0C, hover) | (Theme.ACCENT & 0xFFFFFF));
				g.fill(x + r, y + 1, x + w - r, y + 2, 0x1EFFFFFF);                         // soft top light
				int edge = hot || selected ? (Theme.ACCENT & 0xFFFFFF) | 0xE0000000 : 0x22FFFFFF;
				Theme.roundOutline(g, x, y, w, h, r, edge);
				if (!active) { Theme.round(g, x, y, w, h, r, 0x50000000, 0x50000000); textColor = Theme.TEXT_DIM; }
			}
			case ACTION -> {
				int top = active ? lerpColor(Theme.ACTION, 0xFFFFFFFF, 0.22f * hover) : 0xFF55556A;
				int bottom = active ? Theme.ACTION_DARK : 0xFF3A3A4A;
				Theme.round(g, x + 1, y + 2, w, h, r, 0x40000000, 0x40000000);              // soft drop shadow
				Theme.round(g, x, y, w, h, r, top, bottom);
				g.fill(x + r, y + 1, x + w - r, y + 2, 0x50FFFFFF);                         // gloss
				if (active) shine(g, x, y, w, h, now);
				if (hot) Theme.roundOutline(g, x - 1, y - 1, w + 2, h + 2, r + 1, 0xC0FFFFFF);
				textColor = active ? Theme.TEXT_DARK : Theme.TEXT_DIM;
			}
			case DANGER -> {
				int top = lerpColor(Theme.DANGER, 0xFFFFFFFF, 0.2f * hover);
				Theme.round(g, x, y, w, h, r, top, 0xFFB0213D);
				g.fill(x + r, y + 1, x + w - r, y + 2, 0x40FFFFFF);
				if (hot) Theme.roundOutline(g, x - 1, y - 1, w + 2, h + 2, r + 1, 0xC0FFFFFF);
			}
		}

		String text = getMessage().getString();
		int maxW = w - 4;
		float scale = textScale;
		if (font.width(text) * scale > maxW) scale = Math.max(0.5f, maxW / (float) font.width(text));
		int tw = (int) (font.width(text) * scale);
		int th = (int) (8 * scale);
		int tx = x + (w - tw) / 2;
		int ty = y + (h - th) / 2 + (style == Style.ACTION ? 0 : 1) - (hot && style == Style.ACTION ? 1 : 0);
		g.pose().pushMatrix();
		g.pose().translate(tx, ty);
		g.pose().scale(scale, scale);
		g.text(font, text, 0, 0, textColor, style != Style.ACTION);
		g.pose().popMatrix();
	}

	/** A slanted strip of light that sweeps across big buttons every few seconds. */
	private void shine(GuiGraphicsExtractor g, int x, int y, int w, int h, long now) {
		if (w < 60) return;
		float p = ((now + (long) (x * 37 + y * 11)) % 3200) / 1000f; // sweep takes ~0.9s, then waits
		if (p > 0.9f) return;
		int sx = x - 20 + (int) ((w + 40) * (p / 0.9f));
		g.enableScissor(x, y, x + w, y + h);
		for (int i = 0; i < h; i++) {
			int off = sx - i / 2;
			g.fill(off, y + i, off + 8, y + i + 1, 0x38FFFFFF);
		}
		g.disableScissor();
	}

	private static void clipped(GuiGraphicsExtractor g, int x, int y, int w, int h, int c, int top, int bottom) {
		g.fillGradient(x + c, y, x + w - c, y + h, top, bottom);
		g.fillGradient(x, y + c, x + c, y + h - c, top, bottom);
		g.fillGradient(x + w - c, y + c, x + w, y + h - c, top, bottom);
	}

	private static void border(GuiGraphicsExtractor g, int x, int y, int w, int h, int c, int color) {
		g.fill(x + c, y, x + w - c, y + 1, color);
		g.fill(x + c, y + h - 1, x + w - c, y + h, color);
		g.fill(x, y + c, x + 1, y + h - c, color);
		g.fill(x + w - 1, y + c, x + w, y + h - c, color);
		if (c > 1) { // round the clipped corners with a pixel each
			g.fill(x + 1, y + 1, x + 2, y + 2, color);
			g.fill(x + w - 2, y + 1, x + w - 1, y + 2, color);
			g.fill(x + 1, y + h - 2, x + 2, y + h - 1, color);
			g.fill(x + w - 2, y + h - 2, x + w - 1, y + h - 1, color);
		}
	}

	private static int alpha(int a, float f) { return ((int) (a * f) & 0xFF) << 24; }

	private static int darken(int argb) {
		int a = argb >>> 24, r = (argb >> 16) & 0xFF, gr = (argb >> 8) & 0xFF, b = argb & 0xFF;
		return (a << 24) | ((r * 6 / 10) << 16) | ((gr * 6 / 10) << 8) | (b * 6 / 10);
	}

	static int lerpColor(int a, int b, float t) {
		int r = 0;
		for (int s = 0; s <= 24; s += 8) {
			int ca = (a >>> s) & 0xFF, cb = (b >>> s) & 0xFF;
			r |= ((int) (ca + (cb - ca) * t) & 0xFF) << s;
		}
		return r;
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
