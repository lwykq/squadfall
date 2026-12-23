package dev.squadlobby.client.theme;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.time.LocalDate;

/**
 * Hand-built, animated pixel-art backdrops for each theme, drawn from rectangles so they scale to any
 * window. Layout rule: the lobby UI covers the top bar, the top-right controls and both bottom
 * corners, so every scene keeps its best details in the band between 12% and 64% of the height,
 * across the middle and the left/right sides. Time `t` is in ticks.
 */
public final class Scenes {
	private Scenes() {}

	static final float GROUND = 0.64f;

	public static boolean draw(GuiGraphicsExtractor g, HolidayTheme theme, int w, int h, float t) {
		switch (theme) {
			case CHRISTMAS -> cabin(g, w, h, t);
			case HALLOWEEN -> haunted(g, w, h, t);
			case SUMMER -> beach(g, w, h, t);
			case NEW_YEAR -> newYear(g, w, h, t);
			case VALENTINES -> valentine(g, w, h, t);
			case ST_PATRICKS -> lucky(g, w, h, t);
			case EASTER -> spring(g, w, h, t);
			case THANKSGIVING -> harvest(g, w, h, t);
			case SQUADFALL -> skyIslands(g, w, h, t);
			case SPACE -> space(g, w, h, t);
			case NEON -> neonCity(g, w, h, t);
			case OCEAN -> ocean(g, w, h, t);
			case VOLCANO -> volcano(g, w, h, t);
			case FOREST -> forest(g, w, h, t);
		}
		return true;
	}

	// ================================================================== helpers

	static float rnd(int i, int salt) {
		int x = i * 374761393 + salt * 668265263;
		x = (x ^ (x >>> 13)) * 1274126177;
		return ((x ^ (x >>> 16)) & 0xFFFFFF) / (float) 0x1000000;
	}

	static void rect(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
		if (w > 0 && h > 0) g.fill(x, y, x + w, y + h, c);
	}

	static void tri(GuiGraphicsExtractor g, int cx, int top, int halfW, int height, int c) {
		for (int i = 0; i < height; i++) {
			int hw = (int) ((i + 1) / (float) height * halfW);
			g.fill(cx - hw, top + i, cx + hw + 1, top + i + 1, c);
		}
	}

	static void circle(GuiGraphicsExtractor g, int cx, int cy, int r, int c) {
		for (int dy = -r; dy <= r; dy++) {
			int hw = (int) Math.sqrt(Math.max(0, r * r - dy * dy));
			g.fill(cx - hw, cy + dy, cx + hw + 1, cy + dy + 1, c);
		}
	}

	/** Soft glow: stacked translucent circles. */
	static void glow(GuiGraphicsExtractor g, int cx, int cy, int r, int rgb, int alpha) {
		for (int i = 4; i >= 1; i--) circle(g, cx, cy, r * i / 4, ((alpha / 4) << 24) | (rgb & 0xFFFFFF));
	}

	static void hills(GuiGraphicsExtractor g, int x0, int x1, int bottom, int base, int amp, float period, float phase, int c) {
		for (int x = x0; x < x1; x += 2) {
			int y = base - (int) (amp * (0.5 + 0.5 * Math.sin(x / period + phase)));
			g.fill(x, y, Math.min(x + 2, x1), bottom, c);
		}
	}

	static void cloud(GuiGraphicsExtractor g, int x, int y, int s, int c) {
		rect(g, x, y + s, s * 6, s * 2, c);
		rect(g, x + s, y, s * 2, s * 2, c);
		rect(g, x + s * 3, y - s / 2, s * 2, s * 2, c);
	}

	static void heart(GuiGraphicsExtractor g, int x, int y, int s, int c) {
		rect(g, x, y, s * 2, s * 2, c);
		rect(g, x + s * 3, y, s * 2, s * 2, c);
		rect(g, x - s / 2, y + s, s * 6, s * 2, c);
		rect(g, x + s / 2, y + s * 3, s * 4, s, c);
		rect(g, x + s * 3 / 2, y + s * 4, s * 2, s, c);
	}

	static void pine(GuiGraphicsExtractor g, int cx, int base, int height, int c, int snow) {
		rect(g, cx - 1, base - height / 6, 3, height / 6, 0xFF2A1A10);
		for (int l = 0; l < 3; l++) {
			int top = base - height + l * height / 4;
			tri(g, cx, top, height / 4 + l * height / 12, height / 2, c);
			if (snow != 0) tri(g, cx, top, height / 10 + l * 2, height / 8, snow);
		}
	}

	static int lerp(int a, int b, float f) {
		f = Math.max(0, Math.min(1, f));
		int aa = a >>> 24, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
		int ba = b >>> 24, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
		return ((int) (aa + (ba - aa) * f) << 24) | ((int) (ar + (br - ar) * f) << 16) | ((int) (ag + (bg - ag) * f) << 8) | (int) (ab + (bb - ab) * f);
	}

	static void stars(GuiGraphicsExtractor g, int x0, int y0, int w, int h, float t, int n, int salt) {
		for (int i = 0; i < n; i++) {
			int x = x0 + (int) (rnd(i, salt) * w), y = y0 + (int) (rnd(i, salt + 1) * h);
			double tw = Math.sin(t * 0.06 + i * 1.3);
			if (tw > -0.2) rect(g, x, y, 1, 1, ((int) (120 + tw * 120) << 24) | 0xFFFFFF);
		}
	}

	// ================================================================== Christmas: cozy log cabin

	static void cabin(GuiGraphicsExtractor g, int w, int h, float t) {
		int floorY = (int) (h * GROUND);
		float flicker = (float) (0.8 + 0.12 * Math.sin(t * 0.37) + 0.08 * Math.sin(t * 0.91));

		// log walls
		int logH = Math.max(8, h / 24);
		for (int y = 0, row = 0; y < floorY; y += logH, row++) {
			rect(g, 0, y, w, logH, row % 2 == 0 ? 0xFF5C3621 : 0xFF50301D);
			rect(g, 0, y, w, 1, 0xFF71462B);
			rect(g, 0, y + logH - 1, w, 1, 0xFF2E1A0F);
			for (int k = 0; k < 7; k++) {
				int kx = (int) (rnd(row * 7 + k, 1) * w);
				rect(g, kx, y + logH / 3, 3, 2, 0xFF3A2214);
				rect(g, kx + 1, y + logH / 3 + 1, 1, 1, 0xFF2A180C);
			}
		}
		// corner posts
		rect(g, 0, 0, Math.max(4, w / 90), floorY, 0xFF3A2214);
		rect(g, w - Math.max(4, w / 90), 0, Math.max(4, w / 90), floorY, 0xFF3A2214);

		// ---- big picture window behind the player ----
		int wx = (int) (w * 0.31f), wy = (int) (h * 0.13f), ww = (int) (w * 0.38f), wh = (int) (h * 0.37f);
		g.fillGradient(wx, wy, wx + ww, wy + wh, 0xFF06102A, 0xFF1C3A63);
		// northern lights
		for (int band = 0; band < 3; band++) {
			int col = band == 1 ? 0x2A9B5CFF : 0x2E3DFFB0;
			for (int x = wx; x < wx + ww; x += 2) {
				double yy = wy + wh * (0.22 + band * 0.07) + Math.sin(x * 0.045 + t * 0.03 + band) * wh * 0.06;
				rect(g, x, (int) yy, 2, (int) (wh * 0.12), col);
			}
		}
		stars(g, wx, wy, ww, wh / 2, t, 28, 5);
		glow(g, wx + ww - ww / 6, wy + wh / 5, Math.max(6, ww / 10), 0xFFF6D8, 0x50);
		circle(g, wx + ww - ww / 6, wy + wh / 5, Math.max(3, ww / 22), 0xFFF7F3DA);
		// far snowy hills, pines and a little lit cabin with chimney smoke
		hills(g, wx, wx + ww, wy + wh, wy + wh - wh / 4, wh / 9, ww / 5f, 0.6f, 0xFFB9CBE0);
		int ccx = wx + ww / 4, ccy = wy + wh - wh / 4 - 2;
		rect(g, ccx, ccy - 8, 14, 8, 0xFF3B2516);
		tri(g, ccx + 7, ccy - 15, 10, 7, 0xFFE8F0FA);
		rect(g, ccx + 4, ccy - 5, 3, 3, ((int) (200 * flicker) << 24) | 0xFFC85A);
		rect(g, ccx + 10, ccy - 17, 2, 4, 0xFF2A1A10);
		for (int s = 0; s < 5; s++) {
			float age = ((t * 0.5f + s * 9) % 45) / 45f;
			rect(g, ccx + 10 + (int) (Math.sin(age * 6 + s) * 3), ccy - 18 - (int) (age * wh * 0.25f), 3, 3, ((int) (110 * (1 - age)) << 24) | 0xD8DEE8);
		}
		for (int i = 0; i < 9; i++) {
			int px = wx + (int) (rnd(i, 3) * ww);
			pine(g, px, wy + wh - (int) (rnd(i, 4) * wh / 12), wh / 4 + (int) (rnd(i, 9) * wh / 6), 0xFF16302A, 0xFFEAF2FB);
		}
		hills(g, wx, wx + ww, wy + wh, wy + wh - wh / 12, wh / 20, ww / 3f, 2.0f, 0xFFF2F7FD);
		for (int i = 0; i < 70; i++) { // snowfall outside
			float sp = 0.25f + rnd(i, 5) * 0.45f;
			int sx = wx + (int) (((rnd(i, 6) * ww + Math.sin(t * 0.035 + i) * 4) % ww + ww) % ww);
			int sy = wy + (int) ((rnd(i, 7) * wh + t * sp) % wh);
			rect(g, sx, sy, rnd(i, 8) > 0.8f ? 2 : 1, rnd(i, 8) > 0.8f ? 2 : 1, 0xF0FFFFFF);
		}
		// frost in the corners + frame + panes
		for (int i = 0; i < 6; i++) {
			int fs = (6 - i) * Math.max(2, ww / 60);
			rect(g, wx, wy + i * 2, fs, 2, 0x22FFFFFF);
			rect(g, wx + ww - fs, wy + wh - (i + 1) * 2, fs, 2, 0x22FFFFFF);
		}
		int fr = Math.max(4, w / 110);
		rect(g, wx - fr, wy - fr, ww + fr * 2, fr, 0xFF2A170C);
		rect(g, wx - fr, wy + wh, ww + fr * 2, fr, 0xFF2A170C);
		rect(g, wx - fr, wy, fr, wh, 0xFF2A170C);
		rect(g, wx + ww, wy, fr, wh, 0xFF2A170C);
		rect(g, wx + ww / 2 - fr / 2, wy, fr, wh, 0xFF2A170C);
		rect(g, wx, wy + wh / 2 - fr / 2, ww, fr, 0xFF2A170C);
		// sill with snow, candles
		rect(g, wx - fr * 3, wy + wh + fr, ww + fr * 6, fr + 2, 0xFF3E2516);
		for (int c = 0; c < 2; c++) {
			int cx = c == 0 ? wx + ww / 8 : wx + ww - ww / 8;
			int cy = wy + wh + fr;
			rect(g, cx - 2, cy - 10, 4, 10, 0xFFF3E7D0);
			int fl = (int) (2 * Math.sin(t * 0.6 + c * 2));
			glow(g, cx, cy - 13, 8, 0xFFC860, (int) (0x60 * flicker));
			rect(g, cx - 1, cy - 14 + fl / 2, 2, 4, 0xFFFFD34A);
		}
		// curtains
		int cw = Math.max(8, ww / 9);
		for (int side = 0; side < 2; side++) {
			int cx = side == 0 ? wx - fr - cw / 2 : wx + ww + fr - cw / 2;
			for (int f = 0; f < cw; f += 3) rect(g, cx + f, wy - fr * 2, 3, wh + fr * 3, (f / 3) % 2 == 0 ? 0xFFA3202E : 0xFF8A1A26);
			rect(g, cx - 1, wy + wh / 2, cw + 2, 3, 0xFFE0B23B);
		}
		rect(g, wx - fr * 3, wy - fr * 2 - 3, ww + fr * 6, 3, 0xFF2A170C); // curtain rod

		// ---- fireplace (left) ----
		int fpX = (int) (w * 0.03f), fpW = (int) (w * 0.22f), fpY = (int) (h * 0.30f);
		int fpH = floorY - fpY;
		for (int by = 0; by < fpH; by += 6) for (int bx = -6; bx < fpW; bx += 12) {
			int off = (by / 6) % 2 == 0 ? 0 : 6;
			int sx = Math.max(fpX, fpX + bx + off);
			int ex = Math.min(fpX + fpW, fpX + bx + off + 11);
			rect(g, sx, fpY + by, ex - sx, 5, rnd(by * 31 + bx, 2) > 0.5f ? 0xFF6E6A6C : 0xFF5C585C);
		}
		int fbX = fpX + fpW / 5, fbW = fpW * 3 / 5, fbY = fpY + fpH / 3;
		rect(g, fbX - 2, fbY - 2, fbW + 4, floorY - fbY + 2, 0xFF3C3638);
		rect(g, fbX, fbY, fbW, floorY - fbY, 0xFF120806);
		glow(g, fbX + fbW / 2, floorY - 6, fbW / 2, 0xFF7A1E, (int) (0x90 * flicker));
		for (int i = 0; i < 16; i++) {
			float f = (float) (0.55 + 0.45 * Math.sin(t * 0.55 + i * 1.7));
			int fh = (int) ((floorY - fbY) * (0.3f + 0.5f * rnd(i, 9)) * f);
			int fx = fbX + 2 + (int) (rnd(i, 8) * (fbW - 6));
			rect(g, fx, floorY - 4 - fh, 4, fh, i % 3 == 0 ? 0xFFFFD34A : 0xFFFF7A1E);
			rect(g, fx + 1, floorY - 4 - fh / 2, 2, fh / 2, 0xFFFFF4B0);
		}
		for (int s = 0; s < 8; s++) { // sparks
			float age = ((t * 0.9f + s * 13) % 50) / 50f;
			int sx = fbX + fbW / 2 + (int) (Math.sin(age * 8 + s) * fbW / 4);
			rect(g, sx, floorY - 8 - (int) (age * (floorY - fbY) * 1.1f), 1, 1, ((int) (255 * (1 - age)) << 24) | 0xFFC040);
		}
		rect(g, fbX + 2, floorY - 5, fbW - 4, 3, 0xFF4A2C17); // logs
		rect(g, fbX + 6, floorY - 7, fbW - 12, 3, 0xFF5A361C);
		rect(g, fpX - 6, fpY - 6, fpW + 12, 6, 0xFF3A2214);   // mantel
		rect(g, fpX - 6, fpY - 6, fpW + 12, 1, 0xFF5A3A22);
		for (int x = fpX - 4; x < fpX + fpW + 4; x += 3) {     // garland with lights
			int gy = fpY - 1 + (int) (2 * Math.sin(x * 0.4));
			rect(g, x, gy, 4, 4, 0xFF1E6B3A);
			if ((x / 3) % 4 == 0) rect(g, x + 1, gy + 1, 2, 2, ((x / 3 + (int) (t / 15)) % 2 == 0) ? 0xFFFFD34A : 0xFFFF4D5E);
		}
		int[] stock = {0xFFD93B3B, 0xFF2E9A55, 0xFFF2F2F2, 0xFF3B7BD9};
		for (int i = 0; i < 3; i++) {
			int sx = fpX + fpW / 6 + i * fpW / 3 - 4, sy = fpY + 4;
			rect(g, sx, sy, 7, 14, stock[i]);
			rect(g, sx, sy + 10, 11, 5, stock[i]);
			rect(g, sx - 1, sy, 9, 3, 0xFFFFFFFF);
		}
		// wreath above the fireplace
		int wrx = fpX + fpW / 2, wry = (int) (h * 0.19f), wrr = Math.max(7, h / 26);
		circle(g, wrx, wry, wrr, 0xFF1E6B3A);
		circle(g, wrx, wry, wrr - 4, 0xFF5C3621);
		for (int i = 0; i < 8; i++) rect(g, wrx + (int) (Math.cos(i * 0.785) * (wrr - 2)) - 1, wry + (int) (Math.sin(i * 0.785) * (wrr - 2)) - 1, 2, 2, 0xFFD93B3B);
		rect(g, wrx - 4, wry + wrr - 3, 8, 4, 0xFFD93B3B);

		// ---- Christmas tree (right) ----
		int[] bulbs = {0xFFFF4D5E, 0xFFFFD34A, 0xFF4FC3FF, 0xFF7CFF6B, 0xFFFF8AE0};
		int tx = (int) (w * 0.87f), treeH = (int) (h * 0.38f), treeW = (int) (w * 0.09f);
		int treeTop = floorY - treeH;
		rect(g, tx - 3, floorY - 8, 7, 8, 0xFF4A2C17);
		for (int layer = 0; layer < 4; layer++) {
			int top = treeTop + layer * treeH / 5;
			tri(g, tx, top, treeW / 2 + layer * treeW / 7, treeH / 2 - layer * 2, layer % 2 == 0 ? 0xFF1F7040 : 0xFF1A6237);
		}
		for (int i = 0; i < 30; i++) {
			float fy = 0.16f + rnd(i, 11) * 0.72f;
			int ly = treeTop + (int) (fy * treeH);
			int span = (int) (fy * treeW * 0.85f);
			int lx = tx - span + (int) (rnd(i, 12) * span * 2);
			boolean on = ((int) (t / 9) + i) % 3 != 0;
			int c = bulbs[i % bulbs.length];
			if (on) glow(g, lx + 1, ly + 1, 4, c, 0x50);
			rect(g, lx, ly, 2, 2, on ? c : 0xFF333333);
		}
		for (int i = 0; i < 8; i++) { // baubles
			float fy = 0.3f + rnd(i, 14) * 0.6f;
			int by = treeTop + (int) (fy * treeH), span = (int) (fy * treeW * 0.7f);
			circle(g, tx - span + (int) (rnd(i, 15) * span * 2), by, 2, i % 2 == 0 ? 0xFFE0B23B : 0xFFC0C8D8);
		}
		float starPulse = (float) (0.6 + 0.4 * Math.sin(t * 0.1));
		glow(g, tx, treeTop - 3, 10, 0xFFE066, (int) (0x70 * starPulse));
		rect(g, tx - 3, treeTop - 6, 7, 7, 0xFFFFE066);
		rect(g, tx - 1, treeTop - 9, 3, 13, 0xFFFFE066);
		int[] gifts = {0xFFD93B3B, 0xFF3B7BD9, 0xFFE0B23B, 0xFF8A3BD9};
		for (int i = 0; i < 4; i++) {
			int gs = 9 + (i % 2) * 4, gx = tx - treeW / 2 - 6 + i * (treeW / 3);
			rect(g, gx, floorY - gs, gs, gs, gifts[i]);
			rect(g, gx + gs / 2 - 1, floorY - gs, 2, gs, 0xFFFFFFFF);
			rect(g, gx, floorY - gs / 2 - 1, gs, 2, 0xFFFFFFFF);
			rect(g, gx + gs / 2 - 3, floorY - gs - 2, 6, 2, 0xFFFFFFFF);
		}

		// string lights under the ceiling
		for (int x = 8, i = 0; x < w; x += 12, i++) {
			int sag = (int) (5 * Math.abs(Math.sin((x / (float) w) * Math.PI * 5)));
			boolean on = ((int) (t / 12) + i) % 2 == 0;
			int c = bulbs[i % bulbs.length];
			if (on) glow(g, x, 9 + sag, 5, c, 0x40);
			rect(g, x - 1, 7 + sag, 3, 4, on ? c : 0xFF444444);
		}

		// floor, rug and fire light on the floor
		for (int y = floorY, row = 0; y < h; y += 6, row++) {
			rect(g, 0, y, w, 6, row % 2 == 0 ? 0xFF6E4428 : 0xFF613B21);
			for (int x = (row * 37) % 60; x < w; x += 60) rect(g, x, y, 1, 6, 0xFF3E2414);
		}
		int rugW = (int) (w * 0.34f), rugH = (int) ((h - floorY) * 0.7f);
		rect(g, w / 2 - rugW / 2, floorY + 4, rugW, rugH, 0xFF7E1A25);
		rect(g, w / 2 - rugW / 2 + 4, floorY + 7, rugW - 8, rugH - 6, 0xFFA8263A);
		for (int x = w / 2 - rugW / 2 + 8; x < w / 2 + rugW / 2 - 8; x += 10) rect(g, x, floorY + 10, 4, rugH - 12, 0x30FFFFFF);
		g.fillGradient(0, floorY, fpX + fpW * 2, h, ((int) (0x40 * flicker) << 24) | 0xFF8A30, 0x00FF8A30);

		// warm room light + soft vignette
		g.fillGradient(0, 0, w, h, ((int) (0x14 * flicker) << 24) | 0xFF9A3C, ((int) (0x30 * flicker) << 24) | 0xFF7A20);
		g.fillGradient(0, 0, w, h / 4, 0x40000000, 0x00000000);
	}

	// ================================================================== Halloween: haunted hill

	static void haunted(GuiGraphicsExtractor g, int w, int h, float t) {
		int groundY = (int) (h * GROUND);
		g.fillGradient(0, 0, w, groundY, 0xFF14072A, 0xFF4A1A4E);
		stars(g, 0, 0, w, groundY / 2, t, 50, 21);
		int mx = (int) (w * 0.24f), my = (int) (h * 0.27f), mr = Math.max(14, h / 8);
		glow(g, mx, my, mr * 2, 0xFFE9B0, 0x40);
		circle(g, mx, my, mr, 0xFFF3E2A8);
		circle(g, mx - mr / 3, my - mr / 4, mr / 5, 0xFFDCC98E);
		circle(g, mx + mr / 3, my + mr / 3, mr / 7, 0xFFDCC98E);
		// witch flying across the moon
		float wp = (t % 600) / 600f;
		int wxp = (int) (-40 + wp * (w + 80)), wyp = my - mr / 2 + (int) (Math.sin(wp * 12) * 6);
		rect(g, wxp, wyp, 22, 2, 0xFF0A0410);                      // broom
		rect(g, wxp + 18, wyp - 2, 6, 5, 0xFF0A0410);              // bristles
		rect(g, wxp + 6, wyp - 9, 6, 8, 0xFF0A0410);               // body
		tri(g, wxp + 9, wyp - 17, 4, 7, 0xFF0A0410);               // hat
		rect(g, wxp + 3, wyp - 11, 12, 2, 0xFF0A0410);
		for (int i = 0; i < 3; i++) { // clouds drifting over the moon
			int cx = (int) ((rnd(i, 22) * w + t * 0.12f * (i + 1)) % (w + 120)) - 60;
			cloud(g, cx, (int) (h * (0.16f + i * 0.07f)), 4, 0x50281430);
		}
		// haunted house
		int hx = (int) (w * 0.58f), hw = (int) (w * 0.18f), hy = (int) (h * 0.32f), hh = groundY - hy;
		rect(g, hx, hy, hw, hh, 0xFF120818);
		tri(g, hx + hw / 2, hy - hh / 2, hw / 2 + 8, hh / 2, 0xFF120818);
		rect(g, hx + hw - 12, hy - hh / 2 - 4, 8, hh / 2, 0xFF120818);      // chimney
		rect(g, hx - 10, hy + hh / 3, 12, hh * 2 / 3, 0xFF120818);          // side wing
		tri(g, hx - 4, hy + hh / 3 - 10, 9, 10, 0xFF120818);
		for (int i = 0; i < 4; i++) {
			boolean lit = ((int) (t / 35) + i * 3) % 5 != 0;
			int winx = hx + 8 + (i % 2) * (hw / 2), winy = hy + 10 + (i / 2) * (hh / 3);
			if (lit) glow(g, winx + 4, winy + 4, 8, 0xFFB347, 0x40);
			rect(g, winx, winy, 9, 9, lit ? 0xFFFFB347 : 0xFF2A1630);
			rect(g, winx + 4, winy, 1, 9, 0xFF120818);
		}
		float ghost = (float) Math.max(0, Math.sin(t * 0.02)); // ghost peeking from the attic window
		int gx = hx + hw / 2 - 4, gy = hy - hh / 5;
		rect(g, gx - 2, gy - 2, 12, 12, 0xFF2A1630);
		rect(g, gx, gy + (int) ((1 - ghost) * 6), 8, 8, ((int) (230 * ghost) << 24) | 0xF0F0FF);
		rect(g, gx + 2, gy + 2 + (int) ((1 - ghost) * 6), 1, 2, ((int) (255 * ghost) << 24));
		rect(g, gx + 5, gy + 2 + (int) ((1 - ghost) * 6), 1, 2, ((int) (255 * ghost) << 24));
		rect(g, hx + hw / 2 - 5, groundY - 16, 10, 16, 0xFF2A1408);           // door
		// dead trees
		for (int i = 0; i < 2; i++) {
			int tx = i == 0 ? (int) (w * 0.06f) : (int) (w * 0.9f), ty = (int) (h * 0.30f);
			rect(g, tx, ty, 6, groundY - ty, 0xFF0E0612);
			rect(g, tx - 14, ty + 10, 16, 3, 0xFF0E0612);
			rect(g, tx + 4, ty + 22, 18, 3, 0xFF0E0612);
			rect(g, tx - 10, ty - 8, 3, 18, 0xFF0E0612);
			rect(g, tx + 16, ty + 14, 3, 10, 0xFF0E0612);
			boolean blink = ((int) (t / 50) + i) % 6 == 0;  // glowing eyes in the branches
			if (!blink) { rect(g, tx - 6, ty + 4, 2, 2, 0xFFFFE066); rect(g, tx - 2, ty + 4, 2, 2, 0xFFFFE066); }
		}
		// cobwebs in the corners (below the bar)
		int cy = (int) (h * 0.12f);
		for (int i = 0; i < 6; i++) {
			int len = Math.max(20, w / 18);
			for (int k = 0; k < len; k += 2) rect(g, k, cy + (int) (k * Math.tan(i * 0.25)), 1, 1, 0x60DDDDEE);
			for (int k = 0; k < len; k += 2) rect(g, w - 1 - k, cy + (int) (k * Math.tan(i * 0.25)), 1, 1, 0x60DDDDEE);
		}
		// ground, fence, graves, pumpkins, fog
		g.fillGradient(0, groundY, w, h, 0xFF1A0C20, 0xFF0A0410);
		for (int x = 0; x < w; x += 10) { rect(g, x, groundY - 12, 2, 12, 0xFF0E0612); }
		rect(g, 0, groundY - 9, w, 2, 0xFF0E0612);
		for (int i = 0; i < 6; i++) {
			int gx2 = (int) (w * (0.12f + i * 0.14f)), gy2 = groundY + 4 + (int) (rnd(i, 23) * 6);
			rect(g, gx2, gy2 - 14, 11, 14, 0xFF5A5470);
			rect(g, gx2 + 2, gy2 - 16, 7, 2, 0xFF5A5470);
			rect(g, gx2 + 4, gy2 - 11, 2, 6, 0xFF3A3550);
			rect(g, gx2 + 2, gy2 - 9, 6, 2, 0xFF3A3550);
		}
		for (int i = 0; i < 5; i++) {
			int px = (int) (w * (0.3f + i * 0.1f)), py = groundY - 2;
			float f = (float) (0.65 + 0.35 * Math.sin(t * 0.33 + i * 1.9));
			glow(g, px, py, 14, 0xFF9A30, (int) (0x50 * f));
			circle(g, px, py, 7, 0xFFE86A10);
			rect(g, px - 1, py - 10, 3, 4, 0xFF3B6B1E);
			int eye = lerp(0xFFB34700, 0xFFFFF0A0, f);
			rect(g, px - 4, py - 3, 3, 3, eye); rect(g, px + 2, py - 3, 3, 3, eye); rect(g, px - 3, py + 2, 7, 2, eye);
		}
		for (int i = 0; i < 6; i++) {
			int fx = (int) ((rnd(i, 31) * w + t * (0.18f + i * 0.04f)) % (w + 160)) - 80;
			rect(g, fx, groundY - 8 + i * 5, 160, 6, 0x1CD8C8F0);
		}
	}

	// ================================================================== Summer: beach day

	static void beach(GuiGraphicsExtractor g, int w, int h, float t) {
		int horizon = (int) (h * 0.42f), sandY = (int) (h * 0.60f);
		g.fillGradient(0, 0, w, horizon, 0xFF2F97E8, 0xFFB5E6FF);
		int sx = (int) (w * 0.5f), sy = (int) (h * 0.2f), sr = Math.max(12, h / 13);
		for (int r = 0; r < 12; r++) { // slowly turning sun rays
			double a = r * Math.PI / 6 + t * 0.004;
			for (int k = sr + 4; k < sr * 2; k += 2) rect(g, sx + (int) (Math.cos(a) * k), sy + (int) (Math.sin(a) * k), 2, 2, 0x50FFF2A0);
		}
		glow(g, sx, sy, sr * 2, 0xFFF2A0, 0x50);
		circle(g, sx, sy, sr, 0xFFFFE066);
		for (int i = 0; i < 5; i++) {
			int cx = (int) ((rnd(i, 41) * w + t * 0.12f * (i + 1)) % (w + 100)) - 50;
			cloud(g, cx, (int) (h * (0.07f + 0.08f * rnd(i, 42))), 4, 0xF0FFFFFF);
		}
		for (int i = 0; i < 3; i++) { // seagulls
			int gx = (int) ((rnd(i, 45) * w + t * (0.5f + i * 0.2f)) % (w + 40)) - 20, gy = (int) (h * (0.12f + i * 0.05f));
			boolean up = ((int) (t / 6) + i) % 2 == 0;
			rect(g, gx, gy + (up ? 0 : 2), 4, 1, 0xFF404858); rect(g, gx + 4, gy + 1, 1, 1, 0xFF404858); rect(g, gx + 5, gy + (up ? 0 : 2), 4, 1, 0xFF404858);
		}
		g.fillGradient(0, horizon, w, sandY, 0xFF1A7FC2, 0xFF2BC0CF);
		int bx = (int) ((t * 0.15f) % (w + 60)) - 30, by = horizon + 4; // sailboat
		rect(g, bx, by + 6, 20, 4, 0xFF7A4A2A);
		rect(g, bx + 9, by - 10, 2, 16, 0xFF5A3A22);
		tri(g, bx + 10, by - 10, 7, 14, 0xFFFFFFFF);
		for (int i = 0; i < 30; i++) {
			int wx = (int) ((rnd(i, 43) * w + t * 0.35f) % w), wy = horizon + 6 + (int) (rnd(i, 44) * (sandY - horizon - 8));
			rect(g, wx, wy, 8 + (int) (rnd(i, 46) * 8), 1, 0x90FFFFFF);
		}
		for (int k = 0; k < 6; k++) rect(g, sx - 6 + k * 2, horizon + 4 + k * 5, 12 - k * 2, 2, 0x70FFF2A0); // sun glint
		g.fillGradient(0, sandY, w, h, 0xFFF5DCA4, 0xFFE2BE7C);
		int foam = (int) (4 * Math.sin(t * 0.07));
		rect(g, 0, sandY + foam - 1, w, 3, 0xE0FFFFFF);
		for (int i = 0; i < 2; i++) { // palm trees in the side bands
			int px = i == 0 ? (int) (w * 0.10f) : (int) (w * 0.90f), base = (int) (h * 0.66f), seg = h / 36;
			for (int s = 0; s < 12; s++) rect(g, px + (int) (Math.sin(s * 0.28) * 7) * (i == 0 ? 1 : -1), base - s * seg, 6, seg + 1, s % 2 == 0 ? 0xFF8A5A2B : 0xFF7A4E24);
			int topX = px + (i == 0 ? 7 : -7), topY = base - 12 * seg;
			for (int l = 0; l < 7; l++) {
				double a = l * Math.PI / 6 + Math.sin(t * 0.05 + i) * 0.08;
				for (int k = 0; k < 20; k++) rect(g, topX + (int) (Math.cos(a) * k * 1.6), topY - (int) (Math.sin(a) * k) + k * k / 28, 3, 3, l % 2 == 0 ? 0xFF2E9E4A : 0xFF258A3E);
			}
			circle(g, topX - 2, topY + 4, 3, 0xFF6B4A2A); circle(g, topX + 3, topY + 5, 3, 0xFF6B4A2A);
		}
		int ux = (int) (w * 0.24f), uy = sandY - 4; // umbrella + towel
		rect(g, ux, uy - 10, 2, 22, 0xFFEFEFEF);
		for (int i = 0; i < 4; i++) tri(g, ux + 1, uy - 22, 24 - i * 6, 12, i % 2 == 0 ? 0xFFFF5C5C : 0xFFFFFFFF);
		int ballX = (int) (w * 0.70f), ballY = sandY - 8 - (int) Math.abs(Math.sin(t * 0.08) * 22); // beach ball
		circle(g, ballX, ballY, 6, 0xFFFFFFFF);
		rect(g, ballX - 6, ballY - 1, 12, 3, 0xFFFF5C5C); rect(g, ballX - 1, ballY - 6, 3, 12, 0xFF3FA9F5);
		int crabX = (int) (w * 0.4f + Math.sin(t * 0.02) * w * 0.08f), crabY = sandY + 6; // crab
		rect(g, crabX, crabY, 8, 4, 0xFFE0402A); rect(g, crabX - 3, crabY - 2, 3, 3, 0xFFE0402A); rect(g, crabX + 8, crabY - 2, 3, 3, 0xFFE0402A);
		rect(g, crabX + 2, crabY - 2, 1, 2, 0xFF000000); rect(g, crabX + 5, crabY - 2, 1, 2, 0xFF000000);
	}

	// ================================================================== New Year: midnight city

	static void newYear(GuiGraphicsExtractor g, int w, int h, float t) {
		int groundY = (int) (h * GROUND);
		g.fillGradient(0, 0, w, h, 0xFF040616, 0xFF22184A);
		stars(g, 0, 0, w, h / 2, t, 60, 51);
		// skyline
		for (int i = 0; i < 20; i++) {
			int bw = 16 + (int) (rnd(i, 51) * 26), bh = (int) (h * (0.14f + rnd(i, 52) * 0.30f));
			int bx = (int) (i * (w / 18f)) - 6;
			rect(g, bx, groundY - bh, bw, bh + (h - groundY), 0xFF0B0B1A);
			if (rnd(i, 57) > 0.6f) rect(g, bx + bw / 2, groundY - bh - 8, 1, 8, 0xFF0B0B1A);
			for (int wy = groundY - bh + 4; wy < h - 6; wy += 6) for (int wx = bx + 3; wx < bx + bw - 3; wx += 5) {
				if (rnd(wx * 31 + wy, 53) > 0.55f) rect(g, wx, wy, 2, 3, ((wx + wy + (int) (t / 60)) % 17 == 0) ? 0xC0FF8AE0 : 0xC0FFD86B);
			}
		}
		// clock tower striking midnight
		int ctx = (int) (w * 0.16f), ctw = Math.max(18, w / 22), cth = (int) (h * 0.42f);
		rect(g, ctx, groundY - cth, ctw, cth + (h - groundY), 0xFF12122A);
		tri(g, ctx + ctw / 2, groundY - cth - ctw, ctw / 2 + 3, ctw, 0xFF12122A);
		int ccx = ctx + ctw / 2, ccy = groundY - cth + ctw / 2 + 4, cr = ctw / 2 - 2;
		glow(g, ccx, ccy, cr + 6, 0xFFF2C8, 0x40);
		circle(g, ccx, ccy, cr, 0xFFF4EBD0);
		rect(g, ccx, ccy - cr + 2, 1, cr - 1, 0xFF222222); // both hands at 12
		rect(g, ccx - 1, ccy - cr / 2, 3, cr / 2, 0xFF222222);
		// year banner
		int year = LocalDate.now().getMonthValue() == 12 ? LocalDate.now().getYear() + 1 : LocalDate.now().getYear();
		String s = "HAPPY " + year + "!";
		var font = Minecraft.getInstance().font;
		float pulse = (float) (0.75 + 0.25 * Math.sin(t * 0.12));
		int bx = (int) (w * 0.62f), by = (int) (h * 0.33f);
		g.pose().pushMatrix();
		g.pose().translate(bx, by);
		g.pose().scale(2f, 2f);
		g.text(font, s, -font.width(s) / 2, 0, lerp(0xFFFFB84A, 0xFFFFF4C0, pulse), true);
		g.pose().popMatrix();
		// spotlights sweeping the sky
		for (int i = 0; i < 2; i++) {
			double a = Math.PI * (0.35 + 0.3 * Math.sin(t * 0.015 + i * 2));
			int ox = (int) (w * (0.42f + i * 0.3f));
			for (int k = 0; k < h * 0.55; k += 3) rect(g, ox + (int) (Math.cos(a) * k), groundY - (int) (Math.sin(a) * k), 3 + k / 40, 3, 0x14FFFFE0);
		}
		int[] cs = {0xFFFFD54A, 0xFFFF4FD8, 0xFF4FE3FF, 0xFF7CFF4F, 0xFFFFFFFF};
		for (int i = 0; i < 50; i++) { // confetti
			int x = (int) (rnd(i, 54) * w + Math.sin(t * 0.05 + i) * 6), y = (int) ((rnd(i, 55) * h + t * (0.35f + rnd(i, 56))) % h);
			rect(g, x, y, ((int) (t / 8) + i) % 2 == 0 ? 2 : 1, 2, cs[i % cs.length]);
		}
	}

	// ================================================================== Valentine's: sunset with heart balloons

	static void valentine(GuiGraphicsExtractor g, int w, int h, float t) {
		int groundY = (int) (h * GROUND);
		g.fillGradient(0, 0, w, groundY, 0xFF5A1645, 0xFFFF9E8A);
		int sx = w / 2, sy = (int) (h * 0.5f), sr = Math.max(16, h / 7);
		glow(g, sx, sy, sr * 2, 0xFFC8A0, 0x50);
		circle(g, sx, sy, sr, 0xFFFFD6AE);
		for (int i = 0; i < 5; i++) {
			int cx = (int) ((rnd(i, 61) * w + t * 0.1f) % (w + 80)) - 40;
			heart(g, cx, (int) (h * (0.08f + 0.06f * i)), 2 + i % 2, 0x70FFD6E4);
		}
		for (int b = 0; b < 3; b++) { // heart hot-air balloons
			int bx = (int) (w * (0.15f + b * 0.33f)), by = (int) (h * (0.18f + 0.08f * b) + Math.sin(t * 0.03 + b) * 6);
			int s = 4 - b % 2;
			heart(g, bx, by, s, b == 1 ? 0xFFFF4F7A : 0xFFE0234E);
			rect(g, bx + s * 2, by + s * 5, 1, s * 3, 0xFF5A2A1A); rect(g, bx + s * 3, by + s * 5, 1, s * 3, 0xFF5A2A1A);
			rect(g, bx + s * 3 / 2, by + s * 8, s * 2, s * 2, 0xFF8A5A2B);
		}
		hills(g, 0, w, h, (int) (h * 0.6f), h / 12, w / 6f, 0.4f, 0xFF7A2850);
		g.fillGradient(0, groundY, w, h, 0xFF5A1A3C, 0xFF3A0F28);
		int tx = (int) (w * 0.86f), ty = (int) (h * 0.36f); // blossom tree
		rect(g, tx, ty, 6, groundY - ty, 0xFF4A2A22);
		for (int i = 0; i < 9; i++) circle(g, tx + 3 + (int) ((rnd(i, 65) - 0.5f) * 40), ty + (int) ((rnd(i, 66) - 0.5f) * 26), 9, i % 2 == 0 ? 0xFFFFB3C6 : 0xFFFF8AAE);
		for (int i = 0; i < 16; i++) { // falling petals
			int px = (int) (tx - 30 + rnd(i, 67) * 70 + Math.sin(t * 0.05 + i) * 5), py = (int) ((ty + rnd(i, 68) * h + t * 0.3f) % (groundY - ty) + ty);
			rect(g, px, py, 2, 1, 0xFFFFC6D6);
		}
		for (int i = 0; i < 14; i++) { // roses along the ground
			int rx = (int) (w * 0.05f + rnd(i, 63) * w * 0.25f), ry = groundY - 2 - (int) (rnd(i, 64) * 8);
			rect(g, rx + 2, ry, 1, 8, 0xFF2E7A3A);
			rect(g, rx, ry - 4, 5, 4, 0xFFE0234E); rect(g, rx + 1, ry - 5, 3, 1, 0xFFFF4F7A);
		}
	}

	// ================================================================== St. Patrick's: rainbow & pot of gold

	static void lucky(GuiGraphicsExtractor g, int w, int h, float t) {
		int groundY = (int) (h * GROUND);
		g.fillGradient(0, 0, w, groundY, 0xFF56B4EE, 0xFFC4EAFF);
		for (int i = 0; i < 4; i++) {
			int cx = (int) ((rnd(i, 71) * w + t * 0.1f * (i + 1)) % (w + 100)) - 50;
			cloud(g, cx, (int) (h * (0.07f + 0.07f * rnd(i, 72))), 4, 0xF0FFFFFF);
		}
		int[] bands = {0xA0FF4D4D, 0xA0FF9E3D, 0xA0FFE066, 0xA07CFF6B, 0xA04FA8FF, 0xA09B5CFF};
		int cx = (int) (w * 0.42f), cy = (int) (h * 0.66f), r0 = (int) (h * 0.5f);
		for (int b = 0; b < bands.length; b++) {
			int r = r0 - b * 5;
			for (int a = 0; a <= 180; a++) {
				double rad = Math.toRadians(a);
				rect(g, cx + (int) (Math.cos(rad) * r), cy - (int) (Math.sin(rad) * r), 3, 5, bands[b]);
			}
		}
		hills(g, 0, w, h, (int) (h * 0.58f), h / 10, w / 5f, 0.2f, 0xFF45C764);
		g.fillGradient(0, groundY, w, h, 0xFF2E9E4A, 0xFF1F7A36);
		int px = cx + r0 - 6, py = groundY - 10; // pot of gold with sparkles
		rect(g, px - 11, py, 22, 12, 0xFF1A1A1A); rect(g, px - 13, py, 26, 3, 0xFF2A2A2A);
		for (int i = 0; i < 10; i++) circle(g, px - 9 + i * 2, py - 2 - (i % 3) * 2, 2, 0xFFFFD54A);
		for (int i = 0; i < 6; i++) {
			if (((int) (t / 6) + i * 3) % 7 < 2) { int sx = px - 12 + (int) (rnd(i, 75) * 24), sy = py - 14 + (int) (rnd(i, 76) * 10); rect(g, sx, sy - 2, 1, 5, 0xFFFFFFFF); rect(g, sx - 2, sy, 5, 1, 0xFFFFFFFF); }
		}
		int hx = (int) (w * 0.08f), hw = (int) (w * 0.13f), hy = groundY - (int) (h * 0.14f); // cottage
		rect(g, hx, hy, hw, groundY - hy, 0xFFF2EAD6);
		tri(g, hx + hw / 2, hy - 14, hw / 2 + 6, 14, 0xFFC9A24A);
		rect(g, hx + hw / 2 - 4, groundY - 12, 8, 12, 0xFF2E7A3A);
		rect(g, hx + 4, hy + 5, 7, 6, 0xFF9AD0FF);
		for (int i = 0; i < 40; i++) { // clover field
			int x = (int) (rnd(i, 73) * w), y = groundY - 2 + (int) (rnd(i, 74) * (h - groundY) * 0.3f);
			rect(g, x + 1, y, 2, 2, 0xFF5CF08A); rect(g, x, y + 2, 2, 2, 0xFF5CF08A); rect(g, x + 2, y + 2, 2, 2, 0xFF5CF08A);
		}
	}

	// ================================================================== Easter: spring meadow

	static void spring(GuiGraphicsExtractor g, int w, int h, float t) {
		int groundY = (int) (h * GROUND);
		g.fillGradient(0, 0, w, groundY, 0xFF86CFFF, 0xFFE9F8FF);
		glow(g, (int) (w * 0.8f), (int) (h * 0.18f), Math.max(14, h / 10), 0xFFF2A0, 0x50);
		circle(g, (int) (w * 0.8f), (int) (h * 0.18f), Math.max(8, h / 18), 0xFFFFF0A0);
		for (int i = 0; i < 4; i++) {
			int cx = (int) ((rnd(i, 81) * w + t * 0.1f * (i + 1)) % (w + 100)) - 50;
			cloud(g, cx, (int) (h * (0.07f + 0.08f * rnd(i, 82))), 4, 0xF0FFFFFF);
		}
		hills(g, 0, w, h, (int) (h * 0.56f), h / 12, w / 5f, 0.9f, 0xFF96DE72);
		g.fillGradient(0, groundY, w, h, 0xFF6CC24A, 0xFF4FA238);
		int[] flowers = {0xFFFFB3E6, 0xFFFFF0A3, 0xFFB3D1FF, 0xFFFFFFFF, 0xFFFF9A6A};
		for (int i = 0; i < 50; i++) {
			int fx = (int) (rnd(i, 83) * w), fy = (int) (h * 0.52f + rnd(i, 84) * h * 0.14f);
			rect(g, fx + 1, fy + 3, 1, 3, 0xFF3E8A2E);
			rect(g, fx, fy, 3, 3, flowers[i % flowers.length]); rect(g, fx + 1, fy + 1, 1, 1, 0xFFFFD54A);
		}
		int[] eggs = {0xFFFFB3E6, 0xFFB3FFD9, 0xFFFFF0A3, 0xFFB3D1FF};
		for (int i = 0; i < 7; i++) { // painted eggs hidden in the grass
			int ex = (int) (w * (0.06f + i * 0.14f)), ey = groundY - 9;
			rect(g, ex + 1, ey, 6, 10, eggs[i % 4]); rect(g, ex, ey + 2, 8, 6, eggs[i % 4]);
			rect(g, ex, ey + 4, 8, 1, 0xC0FFFFFF); rect(g, ex + 1, ey + 6, 6, 1, i % 2 == 0 ? 0xC0FF6AA8 : 0xC06AA8FF);
		}
		// bunny hopping across
		float bp = (t % 400) / 400f;
		int bx = (int) (-20 + bp * (w + 40)), hop = (int) Math.abs(Math.sin(t * 0.18) * 12), by = groundY - 10 - hop;
		rect(g, bx, by, 12, 8, 0xFFF4F0EA); rect(g, bx + 9, by - 4, 6, 6, 0xFFF4F0EA);
		rect(g, bx + 10, by - 11, 2, 7, 0xFFF4F0EA); rect(g, bx + 13, by - 11, 2, 7, 0xFFF4F0EA);
		rect(g, bx + 10, by - 9, 1, 4, 0xFFFFB3C6); rect(g, bx - 2, by + 1, 3, 3, 0xFFFFFFFF); rect(g, bx + 13, by - 2, 1, 1, 0xFF000000);
		for (int i = 0; i < 4; i++) { // butterflies
			int fx = (int) (w * (0.2f + i * 0.2f) + Math.sin(t * 0.03 + i) * 30), fy = (int) (h * (0.3f + 0.08f * i) + Math.sin(t * 0.07 + i * 2) * 10);
			boolean open = ((int) (t / 4) + i) % 2 == 0;
			int c = i % 2 == 0 ? 0xFFFF9A3D : 0xFF9B5CFF;
			rect(g, fx - (open ? 3 : 1), fy, open ? 3 : 1, 3, c); rect(g, fx + 1, fy, open ? 3 : 1, 3, c); rect(g, fx, fy, 1, 4, 0xFF2A2A2A);
		}
	}

	// ================================================================== Thanksgiving: harvest farm at sunset

	static void harvest(GuiGraphicsExtractor g, int w, int h, float t) {
		int groundY = (int) (h * GROUND);
		g.fillGradient(0, 0, w, groundY, 0xFFE8743A, 0xFFFFD49A);
		glow(g, (int) (w * 0.5f), (int) (h * 0.5f), Math.max(20, h / 6), 0xFFE0A0, 0x50);
		circle(g, (int) (w * 0.5f), (int) (h * 0.5f), Math.max(12, h / 10), 0xFFFFC870);
		for (int i = 0; i < 3; i++) {
			int cx = (int) ((rnd(i, 91) * w + t * 0.08f * (i + 1)) % (w + 100)) - 50;
			cloud(g, cx, (int) (h * (0.1f + 0.08f * i)), 4, 0x80FFE6C8);
		}
		hills(g, 0, w, h, (int) (h * 0.56f), h / 12, w / 5f, 1.1f, 0xFFB8732E);
		int bx = (int) (w * 0.66f), bw = (int) (w * 0.17f), by = (int) (h * 0.36f), bh = groundY - by; // barn
		rect(g, bx, by, bw, bh, 0xFFA8322A);
		for (int x = bx + 4; x < bx + bw; x += 6) rect(g, x, by, 1, bh, 0xFF8A2620);
		tri(g, bx + bw / 2, by - bh / 2, bw / 2 + 6, bh / 2, 0xFF7A231D);
		rect(g, bx + bw / 2 - 9, by + bh / 3, 18, bh * 2 / 3, 0xFF6B1E18);
		rect(g, bx + bw / 2 - 9, by + bh / 3, 18, 2, 0xFFF2E6D0);
		rect(g, bx + bw / 2 - 9, by + bh / 3, 2, bh * 2 / 3, 0xFFF2E6D0); rect(g, bx + bw / 2 + 7, by + bh / 3, 2, bh * 2 / 3, 0xFFF2E6D0);
		for (int i = 0; i < 4; i++) { // autumn trees (left band)
			int tx = (int) (w * (0.04f + i * 0.08f)), ty = (int) (h * 0.32f);
			rect(g, tx + 6, ty + 16, 5, groundY - ty - 16, 0xFF5A341C);
			circle(g, tx + 8, ty + 10, 14, new int[]{0xFFE0662B, 0xFFD9A030, 0xFFC2402A, 0xFFE89A30}[i]);
			circle(g, tx + 2, ty + 16, 9, new int[]{0xFFD9A030, 0xFFE0662B, 0xFFE89A30, 0xFFC2402A}[i]);
		}
		int sx = (int) (w * 0.42f), sy = groundY - 34; // scarecrow
		rect(g, sx + 6, sy, 2, 34, 0xFF5A341C); rect(g, sx - 6, sy + 10, 26, 2, 0xFF5A341C);
		rect(g, sx + 2, sy + 8, 10, 12, 0xFF3B6BB0); rect(g, sx + 3, sy, 8, 8, 0xFFE6C15A);
		rect(g, sx + 1, sy - 2, 12, 2, 0xFF6B4A2A); rect(g, sx + 3, sy - 6, 8, 4, 0xFF6B4A2A);
		rect(g, sx + 4, sy + 3, 1, 1, 0xFF000000); rect(g, sx + 9, sy + 3, 1, 1, 0xFF000000);
		g.fillGradient(0, groundY, w, h, 0xFF9C6224, 0xFF6E4418);
		for (int i = 0; i < 4; i++) { // hay bales + pumpkins on the ground line
			int hx = (int) (w * (0.2f + i * 0.17f));
			rect(g, hx, groundY - 12, 22, 12, 0xFFE6C15A); rect(g, hx, groundY - 8, 22, 1, 0xFFB8932E);
			circle(g, hx + 30, groundY - 5, 5, 0xFFE8741E); rect(g, hx + 29, groundY - 12, 2, 3, 0xFF3B6B1E);
		}
	}

	// ================================================================== Squadfall: floating sky islands

	static void skyIslands(GuiGraphicsExtractor g, int w, int h, float t) {
		g.fillGradient(0, 0, w, h, 0xFF1A1450, 0xFFE07A6A);
		stars(g, 0, 0, w, h / 3, t, 40, 101);
		for (int i = 0; i < 5; i++) {
			int cx = (int) ((rnd(i, 102) * w + t * 0.1f * (i + 1)) % (w + 100)) - 50;
			cloud(g, cx, (int) (h * (0.45f + 0.08f * i)), 5, 0x40FFFFFF);
		}
		float[][] islands = {{0.12f, 0.36f, 0.16f}, {0.86f, 0.30f, 0.14f}, {0.5f, 0.70f, 0.30f}, {0.30f, 0.18f, 0.08f}, {0.70f, 0.14f, 0.07f}};
		for (int i = 0; i < islands.length; i++) {
			int ix = (int) (w * islands[i][0]), iw = (int) (w * islands[i][2]);
			int iy = (int) (h * islands[i][1] + Math.sin(t * 0.03 + i) * 4);
			for (int k = 0; k < iw / 3; k++) rect(g, ix - (iw / 2) * (iw / 3 - k) / (iw / 3), iy + 4 + k, (iw) * (iw / 3 - k) / (iw / 3), 1, 0xFF4A2E22);
			rect(g, ix - iw / 2, iy, iw, 5, 0xFF4CC24A);               // grass top
			rect(g, ix - iw / 2, iy + 5, iw, 2, 0xFF6B4A2A);
			if (iw > 40) { // waterfall + tree
				int fx = ix + iw / 4;
				for (int k = 0; k < h; k += 3) rect(g, fx, iy + 6 + k, 3, 3, ((k + (int) (t * 2)) % 9 < 3) ? 0xA0E8F6FF : 0x80A8D8FF);
				rect(g, ix - iw / 6, iy - 14, 3, 14, 0xFF5A341C);
				circle(g, ix - iw / 6 + 1, iy - 16, 7, 0xFF2E9E4A);
			}
		}
		// airship drifting across
		float ap = (t % 900) / 900f;
		int ax = (int) (-60 + ap * (w + 120)), ay = (int) (h * 0.25f + Math.sin(t * 0.04) * 5);
		rect(g, ax, ay, 46, 12, 0xFF8A5CFF); rect(g, ax + 4, ay - 3, 38, 3, 0xFF9C74FF); rect(g, ax + 4, ay + 12, 38, 2, 0xFF6A40D8);
		rect(g, ax + 16, ay + 15, 14, 6, 0xFF3A2A5A); rect(g, ax - 4, ay + 3, 4, 6, 0xFF3EE6FF);
		for (int k = 0; k < 4; k++) rect(g, ax - 6 - k * 4, ay + 5 + (int) (Math.sin(t * 0.3 + k) * 2), 3, 2, 0x803EE6FF);
	}

	// ================================================================== Space Station: window onto a ringed planet

	static void space(GuiGraphicsExtractor g, int w, int h, float t) {
		g.fillGradient(0, 0, w, h, 0xFF02030E, 0xFF0A0C2A);
		stars(g, 0, 0, w, h, t, 120, 201);
		// nebula haze
		for (int i = 0; i < 5; i++) glow(g, (int) (w * (0.15f + i * 0.18f)), (int) (h * (0.25f + 0.1f * (i % 2))), h / 5, i % 2 == 0 ? 0x8A5CFF : 0xFF6AD5, 0x30);
		// ringed planet
		int px = (int) (w * 0.66f), py = (int) (h * 0.34f), pr = Math.max(18, h / 7);
		glow(g, px, py, pr * 2, 0x6A8CFF, 0x40);
		for (int y = -pr; y <= pr; y++) {
			int hw = (int) Math.sqrt(Math.max(0, pr * pr - y * y));
			int band = lerp(0xFF3B4FD8, 0xFF8A5CFF, (float) (0.5 + 0.5 * Math.sin(y * 0.35 + t * 0.01)));
			g.fill(px - hw, py + y, px + hw, py + y + 1, band);
			g.fill(px + hw / 3, py + y, px + hw, py + y + 1, 0x50000000); // night side
		}
		for (int a = 0; a < 360; a += 2) { // ring
			double r = Math.toRadians(a);
			int rx = px + (int) (Math.cos(r) * pr * 1.9), ry = py + (int) (Math.sin(r) * pr * 0.45);
			if (Math.sin(r) < 0 && Math.abs(rx - px) < pr * 0.95) continue; // behind the planet
			rect(g, rx, ry, 3, 2, 0xC0D8C8FF);
		}
		// small moon orbiting
		double ma = t * 0.006;
		circle(g, px + (int) (Math.cos(ma) * pr * 2.6), py + (int) (Math.sin(ma) * pr * 0.9), Math.max(3, pr / 6), 0xFFB8B8C8);
		// shooting star
		float sp = (t % 300) / 300f;
		if (sp < 0.25f) {
			int sx = (int) (w * (0.1f + sp * 2.4f)), sy = (int) (h * (0.1f + sp * 0.6f));
			for (int k = 0; k < 14; k++) rect(g, sx - k * 3, sy - k, 2, 1, ((255 - k * 17) << 24) | 0xFFFFFF);
		}
		// station window frame + floor
		int floorY = (int) (h * GROUND);
		int fr = Math.max(6, w / 70);
		for (int i = 0; i < 4; i++) rect(g, (int) (w * (0.02f + i * 0.33f)), 0, fr, floorY, 0xFF1A1C2E);
		rect(g, 0, (int) (h * 0.08f), w, fr / 2, 0xFF1A1C2E);
		g.fillGradient(0, floorY, w, h, 0xFF22263E, 0xFF0E1020);
		for (int x = 0; x < w; x += 24) rect(g, x, floorY, 1, h - floorY, 0x40FFFFFF);
		rect(g, 0, floorY, w, 2, 0xFF3EE6FF);
		for (int i = 0; i < 8; i++) { // blinking console lights
			boolean on = ((int) (t / 10) + i * 3) % 5 != 0;
			rect(g, (int) (w * 0.05f) + i * 6, floorY + 6, 3, 2, on ? (i % 2 == 0 ? 0xFF3EE6FF : 0xFFFF6AD5) : 0xFF333344);
			rect(g, (int) (w * 0.85f) + i * 6, floorY + 6, 3, 2, on ? (i % 3 == 0 ? 0xFFB6FF3B : 0xFF3EE6FF) : 0xFF333344);
		}
	}

	// ================================================================== Neon City: rainy rooftops at night

	static void neonCity(GuiGraphicsExtractor g, int w, int h, float t) {
		int groundY = (int) (h * GROUND);
		g.fillGradient(0, 0, w, h, 0xFF0A0220, 0xFF2A0A40);
		glow(g, w / 2, (int) (h * 0.55f), h / 2, 0xFF3BF0, 0x20);
		var font = Minecraft.getInstance().font;
		String[] signs = {"OPEN", "SQUAD", "24/7", "DROP", "ARCADE", "NOODLES"};
		int[] neon = {0xFFFF3BF0, 0xFF3EE6FF, 0xFFB6FF3B, 0xFFFFD54A};
		for (int layer = 0; layer < 2; layer++) {
			for (int i = 0; i < 14; i++) {
				int bw = 22 + (int) (rnd(i, 211 + layer) * 30), bh = (int) (h * ((layer == 0 ? 0.25f : 0.12f) + rnd(i, 212 + layer) * 0.35f));
				int bx = (int) (i * (w / 12f)) - 10 + layer * 14;
				int col = layer == 0 ? 0xFF140828 : 0xFF0A0418;
				rect(g, bx, groundY - bh, bw, bh + (h - groundY), col);
				for (int wy = groundY - bh + 5; wy < groundY - 4; wy += 7) for (int wx = bx + 3; wx < bx + bw - 3; wx += 6)
					if (rnd(wx * 13 + wy, 213 + layer) > 0.6f) rect(g, wx, wy, 3, 3, layer == 0 ? 0x803EE6FF : 0xA0FF3BF0);
				if (layer == 1 && i % 3 == 1) { // flickering neon sign
					String s = signs[i % signs.length];
					boolean flick = ((int) (t / 7) + i) % 23 != 0;
					int c = neon[i % neon.length];
					int sx = bx + bw / 2 - font.width(s) / 2, sy = groundY - bh - 12;
					if (flick) { glow(g, bx + bw / 2, sy + 4, font.width(s) / 2 + 6, c, 0x40); g.text(font, s, sx, sy, c, false); }
					else g.text(font, s, sx, sy, 0xFF332244, false);
				}
			}
		}
		// flying car
		float cp = (t % 500) / 500f;
		int cx = (int) (w + 40 - cp * (w + 80)), cy = (int) (h * 0.2f + Math.sin(t * 0.05) * 4);
		rect(g, cx, cy, 18, 5, 0xFF2A2A44); rect(g, cx + 4, cy - 3, 9, 3, 0xFF3EE6FF);
		rect(g, cx + 18, cy + 1, 6, 2, 0xA0FF3BF0); rect(g, cx - 2, cy + 3, 2, 2, 0xFFFFD54A);
		// wet rooftop reflecting the lights
		g.fillGradient(0, groundY, w, h, 0xFF1A0A2E, 0xFF06020C);
		for (int i = 0; i < 30; i++) {
			int rx = (int) (rnd(i, 214) * w), rl = 6 + (int) (rnd(i, 215) * 20);
			rect(g, rx, groundY + 3 + (int) (rnd(i, 216) * (h - groundY - 6)), rl, 1, i % 2 == 0 ? 0x50FF3BF0 : 0x503EE6FF);
		}
		rect(g, 0, groundY, w, 2, 0xFFFF3BF0);
	}

	// ================================================================== Deep Ocean: light rays, kelp and fish

	static void ocean(GuiGraphicsExtractor g, int w, int h, float t) {
		int floorY = (int) (h * GROUND);
		g.fillGradient(0, 0, w, h, 0xFF1A8FC8, 0xFF021A30);
		for (int i = 0; i < 6; i++) { // light rays from the surface
			int rx = (int) (w * (0.1f + i * 0.16f) + Math.sin(t * 0.01 + i) * 20);
			for (int y = 0; y < floorY; y += 3) rect(g, rx + y / 4, y, 10 + y / 14, 3, ((int) (0x22 * (1 - y / (float) floorY)) << 24) | 0xE8FFFF);
		}
		for (int i = 0; i < 9; i++) { // fish schools swimming by
			float sp = 0.2f + rnd(i, 221) * 0.4f;
			boolean left = i % 2 == 0;
			int fx = (int) ((rnd(i, 222) * w + t * sp) % (w + 40)) - 20;
			if (left) fx = w - fx;
			int fy = (int) (h * (0.15f + rnd(i, 223) * 0.4f) + Math.sin(t * 0.05 + i) * 4);
			int c = new int[]{0xFFFFB347, 0xFF5CE6FF, 0xFFFF6AB0, 0xFFFFE066}[i % 4];
			for (int k = 0; k < 3; k++) {
				int ox = fx + (left ? k * 9 : -k * 9), oy = fy + (k % 2) * 5;
				rect(g, ox, oy, 6, 3, c);
				rect(g, left ? ox + 6 : ox - 2, oy - 1 + (((int) (t / 5) + k) % 2), 2, 5, c);
				rect(g, left ? ox + 1 : ox + 4, oy, 1, 1, 0xFF000000);
			}
		}
		// whale far away
		float wp = (t % 1500) / 1500f;
		int wx = (int) (-90 + wp * (w + 180)), wy = (int) (h * 0.12f);
		rect(g, wx, wy, 60, 14, 0x60103A5A); rect(g, wx + 8, wy - 4, 40, 4, 0x60103A5A); rect(g, wx - 14, wy + 2, 14, 6, 0x60103A5A);
		// sand floor, coral, kelp
		g.fillGradient(0, floorY, w, h, 0xFFD8C48A, 0xFFA8925A);
		for (int i = 0; i < 12; i++) {
			int kx = (int) (rnd(i, 224) * w), kh = (int) (h * (0.15f + rnd(i, 225) * 0.25f));
			for (int k = 0; k < kh; k += 3) rect(g, kx + (int) (Math.sin(t * 0.04 + k * 0.08 + i) * (k / 12f)), floorY - k, 3, 3, k % 6 == 0 ? 0xFF2E8A4A : 0xFF3FA65A);
		}
		int[] coral = {0xFFFF6AB0, 0xFFFF8A4A, 0xFFB06BFF, 0xFFFFD54A};
		for (int i = 0; i < 10; i++) {
			int cx = (int) (w * (0.04f + i * 0.1f)), ch = 8 + (int) (rnd(i, 226) * 14);
			int c = coral[i % coral.length];
			rect(g, cx, floorY - ch, 3, ch, c); rect(g, cx - 4, floorY - ch / 2 - 4, 3, ch / 2, c); rect(g, cx + 4, floorY - ch / 2 - 6, 3, ch / 2, c);
		}
		for (int i = 0; i < 34; i++) { // rising bubbles
			float sp = 0.3f + rnd(i, 227) * 0.5f;
			int bx = (int) (rnd(i, 228) * w + Math.sin(t * 0.06 + i) * 3), by = floorY - (int) ((rnd(i, 229) * floorY + t * sp) % floorY);
			int s = 1 + (int) (rnd(i, 230) * 3);
			g.outline(bx, by, s + 1, s + 1, 0x90E6FFFF);
		}
	}

	// ================================================================== Volcano: lava flows and an eruption

	static void volcano(GuiGraphicsExtractor g, int w, int h, float t) {
		int groundY = (int) (h * GROUND);
		g.fillGradient(0, 0, w, groundY, 0xFF1A0505, 0xFF6A1A08);
		for (int i = 0; i < 5; i++) { // ash clouds
			int cx = (int) ((rnd(i, 231) * w + t * 0.08f * (i + 1)) % (w + 120)) - 60;
			cloud(g, cx, (int) (h * (0.06f + 0.06f * i)), 6, 0x60201010);
		}
		int vx = w / 2, vtop = (int) (h * 0.22f), vw = (int) (w * 0.36f);
		for (int y = vtop; y < groundY; y++) { // the mountain
			float k = (y - vtop) / (float) (groundY - vtop);
			int hw = (int) (vw * 0.08f + k * vw / 2);
			g.fill(vx - hw, y, vx + hw, y + 1, lerp(0xFF2A1612, 0xFF140A08, k));
		}
		float pulse = (float) (0.6 + 0.4 * Math.sin(t * 0.08));
		glow(g, vx, vtop, (int) (vw * 0.25f), 0xFF6A1E, (int) (0x70 * pulse));
		for (int i = 0; i < 3; i++) { // lava rivers down the slope
			int lx = vx - vw / 10 + i * vw / 10;
			for (int y = vtop; y < groundY; y += 2) {
				float k = (y - vtop) / (float) (groundY - vtop);
				int x = lx + (int) ((i - 1) * k * vw * 0.35f + Math.sin(y * 0.1 + i) * 3);
				boolean bright = ((y + (int) (t * 1.5f)) / 4) % 3 == 0;
				rect(g, x, y, 3, 2, bright ? 0xFFFFD54A : 0xFFFF6A1E);
			}
		}
		for (int i = 0; i < 18; i++) { // lava bombs
			float period = 60 + rnd(i, 232) * 60;
			float p = ((t + rnd(i, 233) * period) % period) / period;
			double ang = -Math.PI / 2 + (rnd(i, 234) - 0.5) * 1.6;
			float v = h * 0.006f * (0.6f + rnd(i, 235));
			float tt = p * 60;
			int bx = vx + (int) (Math.cos(ang) * v * tt), by = vtop + (int) (Math.sin(ang) * v * tt + 0.02f * tt * tt * h / 200f);
			if (by < groundY) rect(g, bx, by, 3, 3, i % 2 == 0 ? 0xFFFFD54A : 0xFFFF6A1E);
		}
		// rocky ground with glowing cracks
		g.fillGradient(0, groundY, w, h, 0xFF241210, 0xFF0C0606);
		for (int i = 0; i < 16; i++) {
			int cx = (int) (rnd(i, 236) * w), cy = groundY + 4 + (int) (rnd(i, 237) * (h - groundY - 8));
			int len = 10 + (int) (rnd(i, 238) * 30);
			for (int k = 0; k < len; k++) rect(g, cx + k, cy + (int) (Math.sin(k * 0.4 + i) * 2), 1, 1, (int) (0xC0 * pulse) << 24 | 0xFF6A1E);
		}
		for (int i = 0; i < 2; i++) { // obsidian spires
			int sx = i == 0 ? (int) (w * 0.08f) : (int) (w * 0.9f);
			tri(g, sx, (int) (h * 0.3f), (int) (w * 0.04f), groundY - (int) (h * 0.3f), 0xFF1A1020);
		}
	}

	// ================================================================== Firefly Forest: moonlit clearing with a campfire

	static void forest(GuiGraphicsExtractor g, int w, int h, float t) {
		int groundY = (int) (h * GROUND);
		g.fillGradient(0, 0, w, groundY, 0xFF061428, 0xFF123A3A);
		stars(g, 0, 0, w, h / 3, t, 60, 241);
		int mx = (int) (w * 0.5f), my = (int) (h * 0.2f), mr = Math.max(10, h / 14);
		glow(g, mx, my, mr * 3, 0xE8F6FF, 0x30);
		circle(g, mx, my, mr, 0xFFEAF2E0);
		// three layers of pine forest, darker towards the front
		int[] layer = {0xFF22524C, 0xFF183E3A, 0xFF0E2A28};
		for (int l = 0; l < 3; l++) {
			int n = 10 + l * 3;
			for (int i = 0; i < n; i++) {
				int px = (int) ((i + rnd(i, 242 + l) * 0.6f) * w / (n - 1)) - 10;
				if (l == 2 && px > w * 0.3f && px < w * 0.7f) continue; // keep a clearing for the squad
				int ph = (int) (h * (0.25f + l * 0.08f + rnd(i, 245 + l) * 0.12f));
				pine(g, px, groundY + l * 3, ph, layer[l], 0);
			}
		}
		g.fillGradient(0, groundY, w, h, 0xFF0E2418, 0xFF040C08);
		// campfire
		int fx = (int) (w * 0.5f), fy = groundY + 10;
		float flicker = (float) (0.75 + 0.15 * Math.sin(t * 0.43) + 0.1 * Math.sin(t * 1.1));
		glow(g, fx, fy - 6, (int) (h * 0.18f), 0xFF8A30, (int) (0x60 * flicker));
		rect(g, fx - 10, fy, 20, 3, 0xFF4A2C17); rect(g, fx - 7, fy - 2, 14, 3, 0xFF5A361C);
		for (int i = 0; i < 10; i++) {
			float f = (float) (0.55 + 0.45 * Math.sin(t * 0.6 + i * 1.7));
			int fh = (int) (14 * f * (0.5f + rnd(i, 247)));
			int ox = fx - 6 + (int) (rnd(i, 248) * 12);
			rect(g, ox, fy - 2 - fh, 3, fh, i % 3 == 0 ? 0xFFFFD34A : 0xFFFF7A1E);
		}
		// an owl watching from a branch
		int ox = (int) (w * 0.14f), oy = (int) (h * 0.33f);
		rect(g, ox - 12, oy + 8, 30, 2, 0xFF2A1A10);
		rect(g, ox, oy, 8, 9, 0xFF5A4A3A);
		boolean blink = ((int) (t / 40)) % 9 == 0;
		if (!blink) { rect(g, ox + 1, oy + 2, 2, 2, 0xFFFFE066); rect(g, ox + 5, oy + 2, 2, 2, 0xFFFFE066); }
		// mushrooms that glow softly
		for (int i = 0; i < 8; i++) {
			int sx = (int) (w * (0.05f + rnd(i, 249) * 0.9f)), sy = groundY + 4 + (int) (rnd(i, 250) * 10);
			int c = i % 2 == 0 ? 0xFF5CF0B0 : 0xFF8FE8FF;
			glow(g, sx + 2, sy - 2, 6, c, 0x30);
			rect(g, sx + 1, sy - 2, 2, 4, 0xFFE8E0D0); rect(g, sx - 1, sy - 4, 6, 2, c);
		}
	}
}