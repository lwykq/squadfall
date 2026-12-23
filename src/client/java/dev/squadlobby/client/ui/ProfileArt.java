package dev.squadlobby.client.ui;

import dev.squadlobby.client.Progression;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Drawing for profile cosmetics: banners (some with patterns), avatar frames, card effects and badges. */
public final class ProfileArt {
	private ProfileArt() {}

	private static float now() { return (System.currentTimeMillis() % 1_000_000L) / 1000f; }

	private static float rnd(int i, int salt) {
		int n = i * 374761393 + salt * 668265263;
		n = (n ^ (n >>> 13)) * 1274126177;
		return ((n ^ (n >>> 16)) & 0xFFFF) / 65536f;
	}

	/** The banner strip at the top of a profile card. */
	public static void banner(GuiGraphicsExtractor g, int x, int y, int w, int h, String id) {
		int c = Progression.color(Progression.BANNERS, id);
		if (c == 0) c = Theme.ACCENT;
		float t = now();
		switch (id) {
			case "legend" -> {
				Theme.round(g, x, y, w, h, 8, 0xFF2A2A2A, 0xFF0E0E0E);
				for (int i = 0; i < w; i += 6) g.fill(x + i, y + h - 4, x + i + 3, y + h - 2, 0xFFFFD54A);
			}
			case "rainbow" -> {
				Theme.round(g, x, y, w, h, 8, 0xFF000000, 0xFF000000);
				for (int i = 2; i < w - 2; i += 2) {
					int col = Progression.hue(((i / (float) w) + t * 0.15f) % 1f);
					g.fillGradient(x + i, y + 1, x + i + 2, y + h, col, Theme.shade(col, 0.6f));
				}
			}
			case "stripes" -> {
				Theme.round(g, x, y, w, h, 8, c, Theme.shade(c, 0.6f));
				int sx = x + (int) (w * 0.62f);
				g.fill(sx, y + 2, sx + 5, y + h, 0xE0FFFFFF);
				g.fill(sx + 8, y + 2, sx + 13, y + h, 0xE0FFFFFF);
			}
			case "starry", "galaxy" -> {
				Theme.round(g, x, y, w, h, 8, c, Theme.shade(c, 0.45f));
				for (int i = 0; i < w / 6; i++) {
					int px = x + 4 + (int) (rnd(i, 3) * (w - 8)), py = y + 3 + (int) (rnd(i, 7) * (h - 6));
					float tw = 0.5f + 0.5f * (float) Math.sin(t * 2.5f + i);
					g.fill(px, py, px + 1, py + 1, ((int) (0x40 + 0xBF * tw) << 24) | 0xFFFFFF);
				}
			}
			case "aurora" -> {
				Theme.round(g, x, y, w, h, 8, 0xFF0A1630, 0xFF050A18);
				for (int i = 2; i < w - 2; i += 2) {
					float wave = (float) Math.sin(i * 0.05f + t * 0.9f) * 0.5f + 0.5f;
					int col = Theme.mix(0xFF3EF0B0, 0xFF9A5CF0, wave);
					int top = y + 3 + (int) ((1 - wave) * h * 0.35f);
					g.fillGradient(x + i, top, x + i + 2, y + h, (col & 0xFFFFFF) | 0xC0000000, (col & 0xFFFFFF) | 0x10000000);
				}
			}
			case "checker" -> {
				Theme.round(g, x, y, w, h, 8, 0xFF1A1A1A, 0xFF1A1A1A);
				for (int cx = 0; cx < w - 4; cx += 6) for (int cy = 0; cy < h - 2; cy += 6)
					if (((cx + cy) / 6) % 2 == 0) g.fill(x + 2 + cx, y + 2 + cy, x + 2 + Math.min(cx + 6, w - 4), y + 2 + Math.min(cy + 6, h - 2), 0xFFEDEDED);
				g.fillGradient(x, y, x + w, y + h, 0x00000000, 0x90000000);
			}
			default -> Theme.round(g, x, y, w, h, 8, c, Theme.shade(c, 0.55f));
		}
	}

	/** A frame around a square avatar (x, y, size = the face itself). */
	public static void frame(GuiGraphicsExtractor g, int x, int y, int s, String id) {
		float t = now();
		int c = Progression.color(Progression.FRAMES, id);
		switch (id) {
			case "none" -> { ring(g, x, y, s, 2, 0xFF0A0814); return; }
			case "rainbow" -> {
				for (int i = 0; i < 4; i++) {
					int col = Progression.hue((t * 0.3f + i * 0.25f) % 1f);
					side(g, x, y, s, 3, i, col);
				}
			}
			case "neon" -> {
				float p = 0.6f + 0.4f * (float) Math.sin(t * 4f);
				ring(g, x - 2, y - 2, s + 4, 1, ((int) (0x70 * p) << 24) | (c & 0xFFFFFF));
				ring(g, x, y, s, 2, c);
			}
			case "flame" -> {
				ring(g, x, y, s, 3, 0xFFC2301A);
				ring(g, x, y, s, 1, 0xFFFF8A1E);
				for (int i = 0; i < s + 6; i += 2) { // flickering flames along the top
					float f = (float) Math.sin(t * 9f + i * 1.7f) * 0.5f + 0.5f;
					int fh = 1 + (int) (f * 4);
					g.fill(x - 3 + i, y - 3 - fh, x - 2 + i, y - 3, f > 0.6f ? 0xFFFFE14A : 0xFFFF8A1E);
				}
			}
			case "leaf" -> {
				ring(g, x, y, s, 3, 0xFF2E6A2A);
				for (int i = 0; i < 4; i++) {
					int lx = i % 2 == 0 ? x - 3 : x + s + 1, ly = i < 2 ? y - 3 : y + s + 1;
					g.fill(lx, ly, lx + 3, ly + 2, 0xFF6ACA4A);
				}
			}
			case "champion" -> {
				ring(g, x, y, s, 3, 0xFFFFC83A);
				ring(g, x - 1, y - 1, s + 2, 1, c);
				g.fill(x + s / 2 - 3, y - 6, x + s / 2 + 3, y - 3, 0xFFFFC83A); // little crown
				g.fill(x + s / 2 - 3, y - 8, x + s / 2 - 2, y - 6, 0xFFFFC83A);
				g.fill(x + s / 2 + 2, y - 8, x + s / 2 + 3, y - 6, 0xFFFFC83A);
				g.fill(x + s / 2 - 1, y - 9, x + s / 2 + 1, y - 6, 0xFFFFC83A);
			}
			default -> {
				ring(g, x, y, s, 3, c);
				ring(g, x, y, s, 1, Theme.mix(c, 0xFFFFFFFF, 0.4f));
				if (id.equals("diamond")) { // a glint running round the frame
					int p = (int) ((t * 40) % (s * 4));
					int gx = p < s ? x + p : p < 2 * s ? x + s : p < 3 * s ? x + 3 * s - p : x;
					int gy = p < s ? y : p < 2 * s ? y + p - s : p < 3 * s ? y + s : y + 4 * s - p;
					g.fill(gx - 2, gy - 2, gx + 1, gy + 1, 0xFFFFFFFF);
				}
			}
		}
	}

	private static void ring(GuiGraphicsExtractor g, int x, int y, int s, int th, int c) {
		g.fill(x - th, y - th, x + s + th, y, c);
		g.fill(x - th, y + s, x + s + th, y + s + th, c);
		g.fill(x - th, y, x, y + s, c);
		g.fill(x + s, y, x + s + th, y + s, c);
	}

	private static void side(GuiGraphicsExtractor g, int x, int y, int s, int th, int i, int c) {
		switch (i) {
			case 0 -> g.fill(x - th, y - th, x + s + th, y, c);
			case 1 -> g.fill(x + s, y, x + s + th, y + s, c);
			case 2 -> g.fill(x - th, y + s, x + s + th, y + s + th, c);
			default -> g.fill(x - th, y, x, y + s, c);
		}
	}

	/** Animated particles over a card area. */
	public static void effect(GuiGraphicsExtractor g, int x, int y, int w, int h, String id) {
		if (id == null || id.equals("none") || w < 10 || h < 10) return;
		float t = now();
		int n = Math.max(8, w * h / 900);
		for (int i = 0; i < n; i++) {
			float a = rnd(i, 1), b = rnd(i, 2), sp = 0.5f + rnd(i, 3);
			switch (id) {
				case "sparkle" -> {
					float tw = (float) Math.sin(t * 3f * sp + i * 2.1f);
					if (tw < 0.4f) continue;
					int px = x + (int) (a * w), py = y + (int) (b * h);
					int col = ((int) (0xFF * (tw - 0.4f) / 0.6f) << 24) | 0xFFE9A8;
					g.fill(px, py - 1, px + 1, py + 2, col);
					g.fill(px - 1, py, px + 2, py + 1, col);
				}
				case "snow" -> {
					float fy = (b + t * 0.08f * sp) % 1f;
					int px = x + (int) ((a * w + Math.sin(t + i) * 3) % w), py = y + (int) (fy * h);
					g.fill(px, py, px + (sp > 1.1f ? 2 : 1), py + (sp > 1.1f ? 2 : 1), 0xC0FFFFFF);
				}
				case "bubbles" -> {
					float fy = 1f - (b + t * 0.06f * sp) % 1f;
					int px = x + (int) (a * w + Math.sin(t * 2 + i) * 2), py = y + (int) (fy * h);
					int col = 0x908FE8FF;
					g.fill(px, py, px + 3, py + 1, col);
					g.fill(px, py + 2, px + 3, py + 3, col);
					g.fill(px - 1, py + 1, px, py + 2, col);
					g.fill(px + 3, py + 1, px + 4, py + 2, col);
				}
				case "stars" -> {
					if (i % 3 != 0) { // twinkling background stars
						float tw = 0.5f + 0.5f * (float) Math.sin(t * 2 + i);
						g.fill(x + (int) (a * w), y + (int) (b * h), x + (int) (a * w) + 1, y + (int) (b * h) + 1, ((int) (0x30 + 0x90 * tw) << 24) | 0xFFFFFF);
						continue;
					}
					float p = (t * 0.25f * sp + a) % 1f;
					int px = x + (int) (p * w * 1.3f) - w / 6, py = y + (int) (b * h * 0.6f + p * h * 0.4f);
					for (int k = 0; k < 6; k++) {
						int qx = px - k * 2, qy = py - k;
						if (qx >= x && qx < x + w && qy >= y && qy < y + h) g.fill(qx, qy, qx + 2, qy + 1, ((0xF0 - k * 0x28) << 24) | 0xFFE9A8);
					}
				}
				case "embers" -> {
					float fy = 1f - (b + t * 0.1f * sp) % 1f;
					int px = x + (int) (a * w + Math.sin(t * 3 + i) * 2), py = y + (int) (fy * h);
					int alpha = (int) (0xE0 * fy);
					g.fill(px, py, px + 1, py + 1, (alpha << 24) | (i % 2 == 0 ? 0xFF8A1E : 0xFFE14A));
				}
				case "hearts" -> {
					float fy = 1f - (b + t * 0.07f * sp) % 1f;
					int px = x + (int) (a * w), py = y + (int) (fy * h);
					int col = ((int) (0xE0 * fy) << 24) | 0xFF6AB0;
					g.fill(px, py, px + 1, py + 1, col);
					g.fill(px + 2, py, px + 3, py + 1, col);
					g.fill(px, py + 1, px + 3, py + 2, col);
					g.fill(px + 1, py + 2, px + 2, py + 3, col);
				}
				case "confetti" -> {
					float fy = (b + t * 0.1f * sp) % 1f;
					int px = x + (int) (a * w), py = y + (int) (fy * h);
					int col = Progression.hue(rnd(i, 9)) & 0xFFFFFF | 0xD0000000;
					boolean flip = Math.sin(t * 6 + i) > 0;
					g.fill(px, py, px + (flip ? 2 : 1), py + (flip ? 1 : 2), col);
				}
				default -> {}
			}
		}
	}

	/** A small coloured pill (badges, rarity). Returns its width. */
	public static int pill(GuiGraphicsExtractor g, Font font, String text, int x, int y, int color) {
		int w = font.width(text) + 6;
		Theme.round(g, x, y, w, 10, 3, (color & 0xFFFFFF) | 0x50000000, (color & 0xFFFFFF) | 0x30000000);
		Theme.roundOutline(g, x, y, w, 10, 3, (color & 0xFFFFFF) | 0xC0000000);
		g.text(font, text, x + 3, y + 1, color, false);
		return w;
	}

	/** Level bar: LV badge, XP bar and coins. Returns nothing; draws into (x, y, w, 24). */
	public static void levelBar(GuiGraphicsExtractor g, Font font, int x, int y, int w, boolean hover) {
		int lvl = Progression.level();
		Theme.round(g, x, y, w, 24, 6, hover ? 0xE0241E40 : 0xD0141020, hover ? 0xE0181430 : 0xD00A0814);
		Theme.roundOutline(g, x, y, w, 24, 6, (Theme.ACCENT & 0xFFFFFF) | (hover ? 0xE0000000 : 0x70000000));
		String lv = Integer.toString(lvl);
		int bw = Math.max(18, font.width(lv) + 8);
		Theme.round(g, x + 3, y + 3, bw, 18, 5, Theme.ACCENT, Theme.shade(Theme.ACCENT, 0.6f));
		g.centeredText(font, lv, x + 3 + bw / 2, y + 8, Theme.TEXT_DARK);
		int bx = x + bw + 7, barW = w - bw - 12;
		int into = Progression.xpIntoLevel();
		// hovering swaps the coins for your exact XP
		String right = hover ? into + "/" + Progression.XP_PER_LEVEL + " XP" : "◆ " + Progression.coins();
		int cw = font.width(right);
		g.text(font, lvl >= Progression.MAX_LEVEL ? "MAX" : "LV " + lvl, bx, y + 3, Theme.TEXT, false);
		g.text(font, right, x + w - cw - 5, y + 3, hover ? Theme.TEXT : 0xFFFFD54A, false);
		Theme.round(g, bx, y + 14, barW, 6, 2, 0x70000000, 0x70000000);
		int fill = (int) (barW * (into / (float) Progression.XP_PER_LEVEL));
		if (fill > 2) Theme.round(g, bx, y + 14, fill, 6, 2, Theme.ACTION, Theme.ACTION_DARK);
	}
}
