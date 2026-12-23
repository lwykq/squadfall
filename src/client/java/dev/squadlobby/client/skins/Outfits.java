package dev.squadlobby.client.skins;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * Outfits: original clothing painted over your own skin, so you keep your face and hair and only the body,
 * arms and legs change. Some add 3D details on the outer skin layer (shoulder pads, hoods, belts).
 * Pass outfits unlock by levelling up; item shop outfits (level 1000) are bought with coins.
 */
public final class Outfits {
	private Outfits() {}

	public static final int SHOP = 1000;

	public enum Part { BODY, ARM, LEG }

	/** Picks a colour for one pixel. v = 0 at the top of the limb/body side, 1 at the bottom; -1 on the top/bottom caps. */
	public interface Painter { int paint(Part part, int x, int y, float v, boolean front); }

	/** detail = optional pixels on the outer layer (0 = nothing there). */
	public record Outfit(String id, String name, int level, Painter painter, Painter detail) {
		public Outfit(String id, String name, int level, Painter painter) { this(id, name, level, painter, null); }
		public boolean shop() { return level >= SHOP; }
	}

	public static final List<Outfit> ALL = List.of(
		new Outfit("hoodie", "Squad Hoodie", 1, (p, x, y, v, f) -> switch (p) {
			case BODY -> f && v > 0.15f && v < 0.55f && (x == 23 || x == 24) && v < 0.4f ? 0xFFFFFFFF // hoodie strings
				: f && v > 0.6f && v < 0.85f && x > 20 && x < 27 ? 0xFF5A3FC0 : 0xFF6E4FE0;          // front pocket
			case ARM -> v > 0.85f ? 0xFFE9C9A8 : 0xFF6E4FE0;
			case LEG -> v > 0.8f ? (v > 0.92f ? 0xFFFFFFFF : 0xFFE8E8E8) : 0xFF3A5A9A;
		}, (p, x, y, v, f) -> p == Part.BODY && !f && v >= 0 && v < 0.25f && x >= 32 ? 0xFF5A3FC0 : 0), // the hood, down on the back
		new Outfit("neon", "Neon Runner", 4, (p, x, y, v, f) -> {
			boolean stripe = v > 0.28f && v < 0.38f;
			if (p == Part.BODY) return f && (Math.abs((x - 20) - (int) (v * 8)) < 1 || Math.abs((27 - x) - (int) (v * 8)) < 1) && v < 0.6f ? 0xFF3EE6FF : 0xFF15151C;
			if (v > 0.85f) return 0xFF3EE6FF;
			return stripe ? 0xFFFF3BF0 : 0xFF15151C;
		}),
		new Outfit("track", "Track Star", 7, (p, x, y, v, f) -> {
			if (p == Part.BODY) return f && v >= 0 && v < 0.45f && (x == 23 || x == 24) ? 0xFFE8E8E8 : 0xFF1E9A5A; // zip
			if (p == Part.ARM) return v > 0.88f ? 0xFFE9C9A8 : (x % 4 == 0 ? 0xFFFFFFFF : 0xFF1E9A5A);       // side stripe
			return v > 0.85f ? (v > 0.94f ? 0xFF222222 : 0xFFFFFFFF) : (x % 4 == 0 ? 0xFFFFFFFF : 0xFF167A46);
		}),
		new Outfit("astro", "Astronaut", 9, (p, x, y, v, f) -> {
			if (p == Part.BODY && f && v > 0.2f && v < 0.55f && x > 20 && x < 27) return (x + y) % 3 == 0 ? 0xFF3EE6FF : 0xFFFF8A1E; // control panel
			if (v > 0.45f && v < 0.52f) return 0xFF9AA0AC;  // joints
			if (v > 0.85f) return 0xFF7A808C;               // boots and gloves
			return 0xFFEDEFF5;
		}, (p, x, y, v, f) -> p == Part.ARM && v >= 0 && v < 0.12f ? 0xFFD0D4DC : 0),
		new Outfit("camo", "Jungle Scout", 14, (p, x, y, v, f) -> {
			if (p == Part.BODY && v > 0.7f && v < 0.8f) return 0xFF5A3A1E;                 // belt
			if (p == Part.LEG && v > 0.82f) return 0xFF2A2018;                             // boots
			int[] cs = {0xFF3F5A2A, 0xFF566E34, 0xFF2E4220, 0xFF6E6A3A};
			return cs[(int) (noise(x / 3, y / 3) * cs.length)];
		}, (p, x, y, v, f) -> p == Part.BODY && v > 0.7f && v < 0.8f ? (f && (x == 23 || x == 24) ? 0xFFC8A040 : 0xFF4A2E16) : 0),
		new Outfit("knight", "Iron Knight", 17, (p, x, y, v, f) -> {
			float k = 0.85f + (float) noise(x * 3, y * 5) * 0.2f;
			int steel = shadeTo(0xFFB8C0CC, k);
			if (p == Part.BODY && f && v > 0.15f && v < 0.6f && (x == 23 || x == 24)) return 0xFFC42A2A; // crest
			if (v > 0.47f && v < 0.53f) return 0xFF6A7080;
			return steel;
		}, (p, x, y, v, f) -> p == Part.ARM && v >= 0 && v < 0.2f ? 0xFF8C94A2 : p == Part.BODY && v > 0.74f && v < 0.82f ? 0xFF3A2410 : 0),
		new Outfit("royal", "Royal Guard", 19, (p, x, y, v, f) -> {
			if (p == Part.BODY && f && (x == 23 || x == 24) && ((int) (v * 12)) % 3 == 1) return 0xFFFFD54A; // gold buttons
			if (v >= 0 && v < 0.08f) return 0xFFFFD54A;                                    // gold trim
			if (p == Part.LEG) return v > 0.75f ? 0xFF111111 : 0xFFEDEDED;
			if (p == Part.ARM && v > 0.85f) return 0xFFFFFFFF;
			return 0xFF4A1E8A;
		}, (p, x, y, v, f) -> p == Part.ARM && v >= 0 && v < 0.1f ? 0xFFFFD54A : 0), // epaulettes
		new Outfit("lava", "Lava Knight", 24, (p, x, y, v, f) -> {
			double n = noise(x, y) + noise(x / 2 + 40, y / 2) * 0.6;
			if (n > 1.25) return 0xFFFF8A1E;
			if (n > 1.12) return 0xFFC2301A;
			return ((x + y) & 1) == 0 ? 0xFF2E2A2C : 0xFF3A3436;
		}),
		new Outfit("captain", "Sky Captain", 28, (p, x, y, v, f) -> {
			if (p == Part.BODY) {
				if (f && x >= 22 && x <= 25 && v >= 0) return 0xFFF2F2F2;                  // shirt
				if (f && v > 0.1f && v < 0.3f && x == 21) return 0xFFFFD54A;                // badge
				return 0xFF1E2A4A;
			}
			if (p == Part.ARM) return v > 0.78f && v < 0.86f ? 0xFFFFD54A : v > 0.86f ? 0xFFE9C9A8 : 0xFF1E2A4A;
			return v > 0.85f ? 0xFF111111 : 0xFF1E2A4A;
		}),
		new Outfit("frost", "Frost Bite", 30, (p, x, y, v, f) -> {
			if (noise(x * 7, y * 5) > 0.93) return 0xFFFFFFFF; // snowflakes
			float k = v < 0 ? 0 : v;
			return mix(0xFFB8ECFF, 0xFF3C8FD8, k);
		}, (p, x, y, v, f) -> v >= 0 && v < 0.1f && p != Part.LEG ? 0xFFFFFFFF : 0), // fluffy collar and cuffs
		new Outfit("shadow", "Shadow Ninja", 35, (p, x, y, v, f) -> {
			if (p == Part.BODY && v > 0.62f && v < 0.72f) return 0xFFC42A2A;          // sash
			if (p != Part.BODY && v > 0.55f && v < 0.62f) return 0xFF2A2A34;           // wraps
			return (x + y) % 5 == 0 ? 0xFF22222C : 0xFF16161E;
		}),
		new Outfit("galaxy", "Galaxy", 40, (p, x, y, v, f) -> {
			if (noise(x * 3, y * 7) > 0.9) return 0xFFFFFFFF;
			if (noise(x * 5 + 9, y * 3) > 0.94) return 0xFF8FE8FF;
			return mix(0xFF2A0F5A, 0xFF120626, (float) noise(x / 4, y / 4));
		}),
		new Outfit("mech", "Mech Suit", 45, (p, x, y, v, f) -> {
			if (p == Part.BODY && f && v > 0.2f && v < 0.45f && x >= 22 && x <= 25) return x == 23 || x == 24 ? 0xFF8FFFFF : 0xFF3EE6FF; // core
			if ((x + (int) (v * 12)) % 6 == 0) return 0xFF3EE6FF;                       // glowing seams
			return (x / 2 + y / 2) % 2 == 0 ? 0xFF3A3E48 : 0xFF2E323A;
		}, (p, x, y, v, f) -> (p == Part.ARM || p == Part.LEG) && v >= 0 && v < 0.16f ? 0xFF4A505C : 0),
		new Outfit("gold", "Golden Legend", 50, (p, x, y, v, f) -> {
			if (v >= 0 && (v < 0.06f || (p == Part.BODY && v > 0.7f && v < 0.78f))) return 0xFF1A1206;
			return mix(0xFFFFE27A, 0xFFB8861C, (float) (noise(x, y) * 0.5 + (v < 0 ? 0 : v) * 0.5));
		}),
		new Outfit("dragon", "Dragon Scale", 55, (p, x, y, v, f) -> {
			boolean scale = (x + (y % 2 == 0 ? 0 : 1)) % 2 == 0;
			if (p == Part.BODY && f && v >= 0) return mix(0xFFFFE0A0, 0xFFE0A050, v); // belly
			return scale ? 0xFF2E8A4A : 0xFF1E6A36;
		}, (p, x, y, v, f) -> p == Part.BODY && !f && v >= 0 && (x == 35 || x == 36) && ((int) (v * 10)) % 2 == 0 ? 0xFFE0A050 : 0), // back spikes
		new Outfit("cosmic", "Cosmic Hero", 70, (p, x, y, v, f) -> {
			if (p == Part.BODY && f && v > 0.12f && v < 0.42f && Math.abs(x - 23.5f) + Math.abs(v * 12 - 3.2f) < 2.6f) return 0xFFFFD54A; // star emblem
			if (p == Part.LEG && v > 0.8f) return 0xFFC42A2A;
			if (p == Part.BODY && v > 0.72f && v < 0.8f) return 0xFFFFD54A;
			return mix(0xFF2050D8, 0xFF102870, v < 0 ? 0 : v);
		}),
		new Outfit("diamond", "Diamond Legend", 85, (p, x, y, v, f) -> {
			double n = noise(x * 2, y * 3);
			if (n > 0.88) return 0xFFFFFFFF;
			return mix(0xFF9AF6FF, 0xFF2AB4D8, (float) (n * 0.6 + (v < 0 ? 0 : v) * 0.4));
		}, (p, x, y, v, f) -> p == Part.ARM && v >= 0 && v < 0.1f ? 0xFFDFFBFF : 0),
		new Outfit("inferno", "Inferno", 100, (p, x, y, v, f) -> {
			float k = v < 0 ? 0 : v;
			double n = noise(x, y / 2 + (int) (k * 3));
			if (n > 0.8 - k * 0.5) return mix(0xFFFFE14A, 0xFFFF6A1E, (float) n);
			return mix(0xFF3A0E06, 0xFF140404, k);
		}),

		// ---- item shop (bought with coins) ----
		new Outfit("beach", "Beach Day", SHOP, (p, x, y, v, f) -> switch (p) {
			case BODY -> (x + y) % 5 == 0 ? 0xFFFFE14A : (x * 3 + y) % 7 == 0 ? 0xFFFF6AB0 : 0xFF2AB4D8; // flower shirt
			case ARM -> v > 0.4f ? 0xFFE9C9A8 : 0xFF2AB4D8;
			case LEG -> v > 0.55f ? 0xFFE9C9A8 : (x % 3 == 0 ? 0xFFFF8A1E : 0xFFFFA34A);
		}),
		new Outfit("tux", "Tuxedo", SHOP, (p, x, y, v, f) -> {
			if (p == Part.BODY && f && x >= 22 && x <= 25 && v >= 0) return v < 0.12f && (x == 23 || x == 24) ? 0xFFC42A2A : 0xFFFFFFFF; // shirt + bow tie
			if (p == Part.ARM && v > 0.86f) return 0xFFFFFFFF;
			return (x + y) % 6 == 0 ? 0xFF1E1E26 : 0xFF14141A;
		}),
		new Outfit("punk", "Street Punk", SHOP, (p, x, y, v, f) -> {
			if (p == Part.BODY) return f && v > 0.2f && v < 0.5f && ((x + y) % 3 == 0) ? 0xFFFF3BF0 : 0xFF1A1A1A;
			if (p == Part.ARM) return v > 0.5f ? 0xFFE9C9A8 : 0xFF1A1A1A;
			return (x + (int) (v * 8)) % 4 == 0 ? 0xFF3A3A3A : 0xFF2E4A8A;
		}, (p, x, y, v, f) -> p == Part.BODY && v >= 0 && (x + y) % 4 == 0 && v < 0.2f ? 0xFFC0C0C8 : 0), // studs
		new Outfit("racer", "Speed Racer", SHOP, (p, x, y, v, f) -> {
			if (p == Part.BODY && f && v >= 0 && (x == 22 || x == 25)) return 0xFFFFFFFF;  // racing stripes
			if (p == Part.ARM && v > 0.86f) return 0xFF1A1A1A;
			if (p == Part.LEG && v > 0.86f) return 0xFF1A1A1A;
			return 0xFFE0203A;
		}),
		new Outfit("bones", "Bone Suit", SHOP, (p, x, y, v, f) -> {
			if (p == Part.BODY && f && v >= 0 && v < 0.6f && ((int) (v * 10)) % 2 == 0 && x > 20 && x < 27) return 0xFFF2F2E8; // ribs
			if (p == Part.BODY && f && (x == 23 || x == 24)) return 0xFFF2F2E8;          // spine
			if (p != Part.BODY && (x % 4 == 1 || x % 4 == 2) && v >= 0) return 0xFFF2F2E8; // limb bones
			return 0xFF111114;
		}),
		new Outfit("candy", "Candy Pop", SHOP, (p, x, y, v, f) -> ((x + y) / 2) % 3 == 0 ? 0xFFFFFFFF : ((x + y) / 2) % 3 == 1 ? 0xFFFF6AB0 : 0xFF8FE8FF),
		new Outfit("arctic", "Arctic Ops", SHOP, (p, x, y, v, f) -> {
			int[] cs = {0xFFF2F4F8, 0xFFD8DEE8, 0xFFB8C2D2, 0xFFE6EAF2};
			if (p == Part.LEG && v > 0.82f) return 0xFF5A6070;
			return cs[(int) (noise(x / 3 + 5, y / 3) * cs.length)];
		}, (p, x, y, v, f) -> p == Part.BODY && v > 0.7f && v < 0.8f ? 0xFF5A6070 : 0),
		new Outfit("samurai", "Samurai", SHOP, (p, x, y, v, f) -> {
			if (p == Part.BODY && f && v >= 0 && v < 0.5f && Math.abs(x - 23.5f) < 1 + v * 6 && Math.abs(x - 23.5f) > v * 6 - 0.5f) return 0xFFF2F2F2; // collar V
			if (p == Part.BODY && v > 0.66f && v < 0.74f) return 0xFF1A1A1A;
			if (p == Part.LEG) return 0xFF2A2A3A;
			return ((int) (v * 10)) % 3 == 0 ? 0xFF8A1E1E : 0xFFA82A2A;
		}, (p, x, y, v, f) -> p == Part.ARM && v >= 0 && v < 0.25f ? (((int) (v * 16)) % 2 == 0 ? 0xFF6A1414 : 0xFFFFD54A) : 0), // shoulder plates
		new Outfit("chefwhites", "Chef Whites", SHOP, (p, x, y, v, f) -> {
			if (p == Part.BODY && f && (x == 22 || x == 25) && ((int) (v * 10)) % 3 == 1) return 0xFF1A1A1A; // buttons
			if (p == Part.LEG) return (x + y) % 2 == 0 ? 0xFF1A1A1A : 0xFFF2F2F2;           // check trousers
			return 0xFFFAFAFA;
		}),
		new Outfit("aurora", "Aurora", SHOP, (p, x, y, v, f) -> {
			float k = v < 0 ? 0.5f : v;
			float wave = (float) Math.sin((x + k * 10) * 0.6) * 0.5f + 0.5f;
			return mix(mix(0xFF3EF0B0, 0xFF7A3EF0, wave), 0xFF0E1430, k * 0.6f);
		})
	);

	public static Outfit byId(String id) {
		for (Outfit o : ALL) if (o.id.equals(id)) return o;
		return null;
	}

	/** Paints the outfit over `basePng` (your skin): head and hair stay, the rest is the outfit. */
	public static byte[] paint(Outfit o, byte[] basePng) throws IOException {
		BufferedImage base = ImageIO.read(new ByteArrayInputStream(basePng));
		BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
		if (base != null) for (int y = 0; y < Math.min(64, base.getHeight()); y++) for (int x = 0; x < Math.min(64, base.getWidth()); x++) img.setRGB(x, y, base.getRGB(x, y));
		// clear the jacket/sleeve/trouser overlays so they don't cover the outfit
		clear(img, 0, 32, 56, 16);
		clear(img, 0, 48, 16, 16);
		clear(img, 48, 48, 16, 16);
		fill(img, o.painter, Part.LEG, 0, 16, 16, 16, 0, false);
		fill(img, o.painter, Part.BODY, 16, 16, 24, 16, 0, false);
		fill(img, o.painter, Part.ARM, 40, 16, 16, 16, 0, false);
		fill(img, o.painter, Part.LEG, 16, 48, 16, 16, 0, false);
		fill(img, o.painter, Part.ARM, 32, 48, 16, 16, 0, false);
		if (o.detail != null) { // 3D details on the outer layer (same x as the inner layer, so painters line up)
			fill(img, o.detail, Part.LEG, 0, 32, 16, 16, -16, true);
			fill(img, o.detail, Part.BODY, 16, 32, 24, 16, -16, true);
			fill(img, o.detail, Part.ARM, 40, 32, 16, 16, -16, true);
			fill(img, o.detail, Part.LEG, 0, 48, 16, 16, 0, true);
			fill(img, o.detail, Part.ARM, 48, 48, 16, 16, 0, true);
		}
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(img, "png", out);
		return out.toByteArray();
	}

	private static void clear(BufferedImage img, int x0, int y0, int w, int h) {
		for (int y = y0; y < y0 + h; y++) for (int x = x0; x < x0 + w; x++) img.setRGB(x, y, 0);
	}

	/**
	 * Fills one part. Shading makes it look like cloth instead of flat colour: sides a bit darker,
	 * a soft light-to-dark fade down each side, darker seams at the edges, plus fabric grain.
	 * overlay = the outer layer: transparent wherever the painter returns 0.
	 */
	private static void fill(BufferedImage img, Painter painter, Part part, int x0, int y0, int w, int h, int yShift, boolean overlay) {
		int depth = 4;
		int frontW = part == Part.BODY ? 8 : 4;
		for (int y = y0; y < y0 + h; y++) {
			for (int x = x0; x < x0 + w; x++) {
				int ly = y - y0, lx = x - x0;
				if (ly < 4 && (lx < depth || lx >= w - 4)) continue; // unused corners of the layout
				float v = ly < 4 ? -1 : (ly - 4) / 11f;
				boolean front = ly >= 4 && lx >= depth && lx < depth + frontW;
				int c = painter.paint(part, x, y + yShift, v, front);
				if (overlay && c == 0) continue;
				float shade = (front ? 1f : 0.86f) * (0.96f + (float) noise(x * 13, y * 17) * 0.08f);
				if (v >= 0) shade *= 1.04f - v * 0.1f;                       // light from above
				boolean seam = ly >= 4 && (lx == depth || lx == depth + frontW - 1 || lx == 0 || lx == w - 1);
				if (seam && !overlay) shade *= 0.92f;
				if (v >= 0 && ly == h - 1) shade *= 0.85f;                    // bottom edge
				img.setRGB(x, y, scale(c, shade));
			}
		}
	}

	private static double noise(int x, int y) {
		int n = x * 374761393 + y * 668265263;
		n = (n ^ (n >>> 13)) * 1274126177;
		return ((n ^ (n >>> 16)) & 0xFFFF) / 65536.0;
	}

	static int mix(int a, int b, float f) {
		f = Math.max(0, Math.min(1, f));
		int r = (int) (((a >> 16) & 0xFF) * (1 - f) + ((b >> 16) & 0xFF) * f);
		int g = (int) (((a >> 8) & 0xFF) * (1 - f) + ((b >> 8) & 0xFF) * f);
		int bl = (int) ((a & 0xFF) * (1 - f) + (b & 0xFF) * f);
		return 0xFF000000 | (r << 16) | (g << 8) | bl;
	}

	private static int shadeTo(int c, float k) { return scale(c, k); }

	private static int scale(int c, float k) {
		int r = Math.min(255, (int) (((c >> 16) & 0xFF) * k));
		int g = Math.min(255, (int) (((c >> 8) & 0xFF) * k));
		int b = Math.min(255, (int) ((c & 0xFF) * k));
		return (c & 0xFF000000) | (r << 16) | (g << 8) | b;
	}
}
