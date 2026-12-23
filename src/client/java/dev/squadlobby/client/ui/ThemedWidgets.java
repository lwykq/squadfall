package dev.squadlobby.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

/** Drawing helpers for vanilla widgets in out-of-game menus (used by the widget theme mixins). */
public final class ThemedWidgets {
	private ThemedWidgets() {}

	/** True in out-of-game menus; in-game menus keep the normal Minecraft look. */
	public static boolean themed() {
		return Minecraft.getInstance().level == null;
	}

	public static int withAlpha(int argb, int alphaColor) {
		int a = ((argb >>> 24) * (alphaColor >>> 24)) / 255;
		return (a << 24) | (argb & 0xFFFFFF);
	}

	public static void button(GuiGraphicsExtractor g, AbstractWidget w, int x, int y, int width, int height, int alphaColor) {
		boolean hot = w.isHoveredOrFocused() && w.active;
		int fill = !w.active ? 0x90100C26 : hot ? Theme.PANEL_HOVER : Theme.PANEL;
		int border = !w.active ? 0x20FFFFFF : hot ? Theme.ACCENT : Theme.PANEL_BORDER;
		g.fill(x, y, x + width, y + height, withAlpha(fill, alphaColor));
		g.outline(x, y, width, height, withAlpha(border, alphaColor));
		if (hot) g.fill(x + 1, y + height - 2, x + width - 1, y + height - 1, withAlpha(Theme.ACCENT, alphaColor));
	}

	public static void sliderTrack(GuiGraphicsExtractor g, AbstractWidget w, int x, int y, int width, int height, int alphaColor) {
		g.fill(x, y, x + width, y + height, withAlpha(Theme.PANEL, alphaColor));
		g.outline(x, y, width, height, withAlpha(w.isHoveredOrFocused() ? Theme.ACCENT : Theme.PANEL_BORDER, alphaColor));
	}

	public static void sliderHandle(GuiGraphicsExtractor g, int x, int y, int width, int height, int alphaColor) {
		g.fillGradient(x, y, x + width, y + height, withAlpha(Theme.ACCENT, alphaColor), withAlpha(0xFF1FA6C4, alphaColor));
	}

	public static void textBox(GuiGraphicsExtractor g, AbstractWidget w, int x, int y, int width, int height) {
		g.fill(x, y, x + width, y + height, 0xE00B0820);
		g.outline(x, y, width, height, w.isFocused() ? Theme.ACCENT : Theme.PANEL_BORDER);
	}
}
