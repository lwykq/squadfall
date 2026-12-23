package dev.squadlobby.client.ui;

import dev.squadlobby.client.theme.HolidayTheme;
import dev.squadlobby.client.theme.ThemeManager;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Squadfall's palette and backdrop. The colours come from the active {@link HolidayTheme}
 * (Christmas, Halloween, ...) and are swapped in by {@link ThemeManager}.
 */
public final class Theme {
	private Theme() {}

	public static int BG_TOP = 0xFF1A1240;
	public static int BG_BOTTOM = 0xFF07051A;
	public static int GLOW_A = 0x3EE6FF;
	public static int GLOW_B = 0x8A5CFF;
	public static int PANEL = 0xC0140F33;
	public static int PANEL_HOVER = 0xE02A2166;
	public static final int PANEL_BORDER = 0x40FFFFFF;
	public static int ACCENT = 0xFF3EE6FF;
	public static int ACTION = 0xFFB6FF3B;
	public static int ACTION_DARK = 0xFF6FA81A;
	public static final int DANGER = 0xFFFF4D6D;
	public static final int TEXT = 0xFFFFFFFF;
	public static final int TEXT_DIM = 0xFFB4AFD6;
	public static final int TEXT_DARK = 0xFF0B0820;
	private static HolidayTheme.Particles particles = HolidayTheme.Particles.STARS;

	public static void apply(HolidayTheme t) {
		BG_TOP = t.bgTop;
		BG_BOTTOM = t.bgBottom;
		GLOW_A = t.glowA;
		GLOW_B = t.glowB;
		PANEL = t.panel;
		PANEL_HOVER = 0xE0000000 | brighten(t.panel, 0x1C);
		ACCENT = t.accent;
		ACTION = t.action;
		ACTION_DARK = t.actionDark;
		particles = t.particles;
	}

	private static int brighten(int c, int amt) {
		int r = Math.min(255, ((c >> 16) & 0xFF) + amt), g = Math.min(255, ((c >> 8) & 0xFF) + amt), b = Math.min(255, (c & 0xFF) + amt);
		return (r << 16) | (g << 8) | b;
	}

	/** Animated themed backdrop: gradient, drifting glow, and the theme's particles. time is in ticks. */
	public static void background(GuiGraphicsExtractor g, int w, int h, float time) {
		HolidayTheme theme = ThemeManager.applyIfChanged();
		float[] cam = camera(w, h);
		// far layer: the scene, slightly zoomed so it can drift with the camera without showing edges
		g.pose().pushMatrix();
		g.pose().translate(w / 2f - cam[0] * w * 0.022f, h / 2f - cam[1] * h * 0.016f);
		g.pose().scale(1.06f, 1.06f);
		g.pose().translate(-w / 2f, -h / 2f);
		boolean scene = dev.squadlobby.client.theme.Scenes.draw(g, theme, w, h, time);
		g.pose().popMatrix();
		if (scene) {
			// near layer: theme particles move further with the camera than the room does (depth)
			if (particles != HolidayTheme.Particles.SNOW && particles != HolidayTheme.Particles.BUBBLES
				&& particles != HolidayTheme.Particles.EGGS) {
				g.pose().pushMatrix();
				g.pose().translate(-cam[0] * w * 0.05f, -cam[1] * h * 0.035f);
				Particles.draw(g, particles, w, h, time);
				g.pose().popMatrix();
			}
			g.fillGradient(0, 0, w, h, 0x1A000000, 0x40000000); // keeps menus readable on busy scenes
			depth(g, w, h, time, cam);
			return;
		}
		g.fillGradient(0, 0, w, h, BG_TOP, BG_BOTTOM);
		for (int i = 0; i < 6; i++) {
			float phase = time * 0.01f + i * 1.7f;
			int cx = (int) (w * (0.5 + 0.45 * Math.sin(phase)));
			int bw = w / 5;
			int alpha = 0x10 + (int) (0x08 * Math.sin(phase * 1.3));
			int color = (alpha << 24) | (i % 2 == 0 ? GLOW_A : GLOW_B);
			g.fillGradient(cx - bw / 2, 0, cx + bw / 2, h, color, 0x00000000);
		}
		Particles.draw(g, particles, w, h, time);
		g.fillGradient(0, h * 2 / 3, w, h, 0x00000000, 0x30000000 | GLOW_A);
	}

	// ---- camera / depth ----

	private static float camX, camY;
	private static long camFrame;

	/** Smoothed "camera" offset in -1..1 from the mouse position, with a slow idle drift so it's never static. */
	private static float[] camera(int w, int h) {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		long now = System.currentTimeMillis();
		float tx = 0, ty = 0;
		try {
			var win = mc.getWindow();
			tx = (float) (mc.mouseHandler.xpos() / Math.max(1, win.getScreenWidth()) * 2 - 1);
			ty = (float) (mc.mouseHandler.ypos() / Math.max(1, win.getScreenHeight()) * 2 - 1);
		} catch (Throwable ignored) {
		}
		float t = now / 1000f;
		tx = Math.max(-1, Math.min(1, tx)) * 0.8f + 0.2f * (float) Math.sin(t * 0.21f);
		ty = Math.max(-1, Math.min(1, ty)) * 0.8f + 0.2f * (float) Math.sin(t * 0.17f + 1);
		float dt = camFrame == 0 ? 1 : Math.min(0.1f, (now - camFrame) / 1000f);
		camFrame = now;
		float k = 1f - (float) Math.exp(-dt * 3f);
		camX += (tx - camX) * k;
		camY += (ty - camY) * k;
		return new float[]{camX, camY};
	}

	/** Foreground depth: soft out-of-focus lights close to the camera, and a vignette around the edges. */
	private static void depth(GuiGraphicsExtractor g, int w, int h, float time, float[] cam) {
		for (int i = 0; i < 7; i++) {
			float sp = 0.08f + Particles.rnd(i, 31) * 0.12f;
			int r = 6 + (int) (Particles.rnd(i, 32) * 14);
			int bx = (int) ((Particles.rnd(i, 33) * (w + 2 * r) + time * sp * 4) % (w + 2 * r)) - r - (int) (cam[0] * w * 0.09f);
			int by = (int) (h * (0.15f + 0.7f * Particles.rnd(i, 34)) + 8 * Math.sin(time * 0.02 + i)) - (int) (cam[1] * h * 0.06f);
			int col = i % 2 == 0 ? GLOW_A : GLOW_B;
			for (int ring = r; ring > 0; ring -= 2) { // soft disc: stacked faint rows
				int a = Math.min(0x16, 3 + (r - ring));
				for (int dy = -ring; dy <= ring; dy += 2) {
					int half = (int) Math.sqrt(Math.max(0, ring * ring - dy * dy));
					g.fill(bx - half, by + dy, bx + half, by + dy + 2, (a << 24) | col);
				}
			}
		}
		// vignette: darker edges pull your eye to the middle and make the room feel deeper
		int band = Math.max(20, w / 7);
		for (int i = 0; i < 10; i++) {
			int a = (10 - i) * 7;
			int x0 = i * band / 10, x1 = (i + 1) * band / 10;
			g.fill(x0, 0, x1, h, a << 24);
			g.fill(w - x1, 0, w - x0, h, a << 24);
		}
		g.fillGradient(0, 0, w, h / 5, 0x50000000, 0x00000000);
		g.fillGradient(0, h - h / 5, w, h, 0x00000000, 0x60000000);
	}

	/** Glassy rounded panel: soft vertical shade, faint top highlight, thin edge (accent when hovered). */
	public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hover) {
		int base = hover ? PANEL_HOVER : PANEL;
		round(g, x, y, w, h, 5, base, shade(base, 0.7f));
		g.fill(x + 5, y + 1, x + w - 5, y + 2, 0x22FFFFFF);
		roundOutline(g, x, y, w, h, 5, hover ? (ACCENT & 0xFFFFFF) | 0xD0000000 : 0x26FFFFFF);
	}

	// ---- rounded shapes (drawn as pixel rows, so they stay crisp at any GUI scale) ----

	private static int inset(int r, int row) {
		double d = r - row - 0.5;
		return r - (int) Math.round(Math.sqrt(Math.max(0, r * r - d * d)));
	}

	/** Rounded rectangle with a vertical gradient from top to bottom colour. */
	public static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int top, int bottom) {
		r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
		for (int i = 0; i < r; i++) {
			int in = inset(r, i);
			g.fill(x + in, y + i, x + w - in, y + i + 1, mix(top, bottom, (i + 0.5f) / h));
			g.fill(x + in, y + h - 1 - i, x + w - in, y + h - i, mix(top, bottom, (h - i - 0.5f) / h));
		}
		if (h - 2 * r > 0) g.fillGradient(x, y + r, x + w, y + h - r, mix(top, bottom, r / (float) h), mix(top, bottom, (h - r) / (float) h));
	}

	public static void roundOutline(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int color) {
		r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
		g.fill(x + r, y, x + w - r, y + 1, color);
		g.fill(x + r, y + h - 1, x + w - r, y + h, color);
		g.fill(x, y + r, x + 1, y + h - r, color);
		g.fill(x + w - 1, y + r, x + w, y + h - r, color);
		int prev = r;
		for (int i = 0; i < r; i++) { // corner arcs: each row covers from this row's edge to the previous one
			int in = inset(r, i);
			int x0 = in, x1 = Math.max(in + 1, i == 0 ? r : prev);
			g.fill(x + x0, y + i, x + x1, y + i + 1, color);                       // top-left
			g.fill(x + w - x1, y + i, x + w - x0, y + i + 1, color);               // top-right
			g.fill(x + x0, y + h - 1 - i, x + x1, y + h - i, color);               // bottom-left
			g.fill(x + w - x1, y + h - 1 - i, x + w - x0, y + h - i, color);       // bottom-right
			prev = in;
		}
	}

	public static int mix(int a, int b, float t) {
		t = Math.max(0, Math.min(1, t));
		int r = 0;
		for (int s = 0; s <= 24; s += 8) {
			int ca = (a >>> s) & 0xFF, cb = (b >>> s) & 0xFF;
			r |= ((int) (ca + (cb - ca) * t) & 0xFF) << s;
		}
		return r;
	}

	public static int shade(int argb, float f) {
		int a = argb >>> 24, r = (int) (((argb >> 16) & 0xFF) * f), gr = (int) (((argb >> 8) & 0xFF) * f), b = (int) ((argb & 0xFF) * f);
		return (a << 24) | (r << 16) | (gr << 8) | b;
	}

	/** Draws text scaled up (for big headings). */
	public static void bigText(GuiGraphicsExtractor g, Font font, String s, int x, int y, float scale, int color) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		g.text(font, s, 0, 0, color, true);
		g.pose().popMatrix();
	}

	public static void bigCenteredText(GuiGraphicsExtractor g, Font font, String s, int cx, int y, float scale, int color) {
		int w = (int) (font.width(s) * scale);
		bigText(g, font, s, cx - w / 2, y, scale, color);
	}

	public static String trim(Font font, String s, int maxWidth) {
		if (font.width(s) <= maxWidth) return s;
		String dots = "...";
		while (!s.isEmpty() && font.width(s + dots) > maxWidth) s = s.substring(0, s.length() - 1);
		return s + dots;
	}

	/** Stateless pixel particles: positions come from the particle index and the time. */
	static final class Particles {
		private Particles() {}

		static float rnd(int i, int salt) {
			int x = i * 374761393 + salt * 668265263;
			x = (x ^ (x >>> 13)) * 1274126177;
			return ((x ^ (x >>> 16)) & 0xFFFFFF) / (float) 0x1000000;
		}

		static void draw(GuiGraphicsExtractor g, HolidayTheme.Particles kind, int w, int h, float t) {
			switch (kind) {
				case SNOW -> fall(g, w, h, t, 70, 0.35f, 0.6f, (x, y, i) -> {
					int s = rnd(i, 9) > 0.7f ? 2 : 1;
					g.fill(x, y, x + s, y + s, rnd(i, 5) > 0.5f ? 0xE0FFFFFF : 0x90DDEEFF);
				});
				case LEAVES -> fall(g, w, h, t, 34, 0.45f, 1.2f, (x, y, i) -> {
					int[] cs = {0xE0FF8A1E, 0xE0D9442B, 0xE0FFC24A, 0xE09C5A2A};
					int c = cs[i % cs.length];
					g.fill(x, y, x + 3, y + 2, c);
					g.fill(x + 1, y + 2, x + 2, y + 3, c);
				});
				case CLOVERS -> fall(g, w, h, t, 26, 0.3f, 0.8f, (x, y, i) -> {
					int c = i % 5 == 0 ? 0xD0FFD54A : 0xC05CF08A;
					g.fill(x + 1, y, x + 3, y + 2, c);
					g.fill(x, y + 2, x + 2, y + 4, c);
					g.fill(x + 2, y + 2, x + 4, y + 4, c);
				});
				case EGGS -> fall(g, w, h, t, 20, 0.22f, 0.5f, (x, y, i) -> {
					int[] cs = {0xD0FFB3E6, 0xD0B3FFD9, 0xD0FFF0A3, 0xD0B3D1FF};
					int c = cs[i % cs.length];
					g.fill(x + 1, y, x + 4, y + 6, c);
					g.fill(x, y + 1, x + 5, y + 5, c);
					g.fill(x, y + 3, x + 5, y + 4, 0x60FFFFFF);
				});
				case HEARTS -> rise(g, w, h, t, 22, 0.3f, (x, y, i) -> {
					int c = i % 3 == 0 ? 0xD0FFB3C6 : 0xD0FF5C8A;
					g.fill(x, y, x + 2, y + 2, c);
					g.fill(x + 3, y, x + 5, y + 2, c);
					g.fill(x, y + 1, x + 5, y + 3, c);
					g.fill(x + 1, y + 3, x + 4, y + 4, c);
					g.fill(x + 2, y + 4, x + 3, y + 5, c);
				});
				case BUBBLES -> rise(g, w, h, t, 26, 0.35f, (x, y, i) -> {
					int s = 2 + (int) (rnd(i, 4) * 4);
					g.outline(x, y, s, s, 0x90E6FFFF);
				});
				case BATS -> {
					rise(g, w, h, t, 30, 0.25f, (x, y, i) -> g.fill(x, y, x + 1, y + 1, i % 2 == 0 ? 0xC0FF8A1E : 0x90C68AFF));
					for (int i = 0; i < 5; i++) { // bats flapping across
						float speed = 0.6f + rnd(i, 11) * 0.8f;
						int x = (int) ((rnd(i, 12) * w + t * speed) % (w + 40)) - 20;
						int y = (int) (h * 0.12f + rnd(i, 13) * h * 0.45f + 6 * Math.sin(t * 0.08 + i));
						boolean up = ((int) (t / 4) + i) % 2 == 0;
						int c = 0xF0120612;
						g.fill(x + 3, y, x + 5, y + 2, c);
						g.fill(x, up ? y - 1 : y + 1, x + 3, up ? y : y + 2, c);
						g.fill(x + 5, up ? y - 1 : y + 1, x + 8, up ? y : y + 2, c);
					}
				}
				case FIREWORKS -> {
					int[] cs = {0xFFFFD54A, 0xFFFF4FD8, 0xFF4FE3FF, 0xFF7CFF4F, 0xFFFF6A4F};
					for (int b = 0; b < 5; b++) {
						float period = 70 + rnd(b, 1) * 50;
						float local = (t + rnd(b, 2) * period) % period;
						int cycle = (int) ((t + rnd(b, 2) * period) / period);
						int cx = (int) (w * (0.1f + 0.8f * rnd(b * 31 + cycle, 3)));
						int cy = (int) (h * (0.12f + 0.4f * rnd(b * 17 + cycle, 4)));
						float r = local * 0.9f;
						int alpha = Math.max(0, 255 - (int) (local * 3.2f));
						int c = (alpha << 24) | (cs[(b + cycle) % cs.length] & 0xFFFFFF);
						for (int k = 0; k < 14; k++) {
							double a = k * Math.PI * 2 / 14;
							int px = cx + (int) (Math.cos(a) * r), py = cy + (int) (Math.sin(a) * r + local * local * 0.004);
							g.fill(px, py, px + 2, py + 2, c);
						}
					}
				}
				case RAIN -> fall(g, w, h, t, 90, 2.6f, 0.1f, (x, y, i) -> g.fill(x, y, x + 1, y + 5, i % 4 == 0 ? 0x70FF3BF0 : 0x608FD8FF));
				case EMBERS -> rise(g, w, h, t, 40, 0.5f, (x, y, i) -> {
					int c = i % 3 == 0 ? 0xE0FFD54A : 0xD0FF6A1E;
					int s = rnd(i, 7) > 0.7f ? 2 : 1;
					g.fill(x, y, x + s, y + s, c);
				});
				case FIREFLIES -> {
					for (int i = 0; i < 26; i++) {
						int x = (int) (rnd(i, 1) * w + 30 * Math.sin(t * 0.011 + i * 2.1));
						int y = (int) (h * (0.2f + 0.65f * rnd(i, 2)) + 18 * Math.sin(t * 0.017 + i * 1.3));
						double glow = 0.5 + 0.5 * Math.sin(t * 0.09 + i * 2.7);
						if (glow < 0.15) continue;
						g.fill(x - 1, y - 1, x + 2, y + 2, ((int) (glow * 0x40) << 24) | 0xD8FF6A);
						g.fill(x, y, x + 1, y + 1, ((int) (glow * 255) << 24) | 0xF4FFB0);
					}
				}
				case STARS -> {
					for (int i = 0; i < 40; i++) {
						int x = (int) (rnd(i, 1) * w), y = (int) (rnd(i, 2) * h * 0.7f);
						double tw = Math.sin(t * 0.05 + i * 1.3);
						if (tw > 0.3) g.fill(x, y, x + 1, y + 1, ((int) (tw * 200) << 24) | 0xFFFFFF);
					}
				}
			}
		}

		interface Dot { void at(int x, int y, int i); }

		static void fall(GuiGraphicsExtractor g, int w, int h, float t, int n, float speed, float sway, Dot dot) {
			for (int i = 0; i < n; i++) {
				float sp = speed * (0.6f + rnd(i, 1) * 0.8f);
				int y = (int) ((rnd(i, 2) * (h + 20) + t * sp) % (h + 20)) - 10;
				int x = (int) (rnd(i, 3) * w + Math.sin(t * 0.03 + i) * 6 * sway);
				dot.at(x, y, i);
			}
		}

		static void rise(GuiGraphicsExtractor g, int w, int h, float t, int n, float speed, Dot dot) {
			for (int i = 0; i < n; i++) {
				float sp = speed * (0.6f + rnd(i, 1) * 0.8f);
				int y = h + 10 - (int) ((rnd(i, 2) * (h + 20) + t * sp) % (h + 20));
				int x = (int) (rnd(i, 3) * w + Math.sin(t * 0.04 + i) * 4);
				dot.at(x, y, i);
			}
		}
	}
}
