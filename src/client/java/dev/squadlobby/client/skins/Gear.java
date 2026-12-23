package dev.squadlobby.client.skins;

import dev.squadlobby.client.LobbyConfig;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * Hats and back items: painted onto the outer (3D) layer of whatever skin you wear, so they work with
 * your own skin, Locker skins and outfits. Squadmates see them too, and so does everyone in game.
 * All designs are Squadfall's own.
 */
public final class Gear {
	private Gear() {}

	/** A face of the head (hats) or of the body (back items). Pixel (x, y): x left to right, y top to bottom. */
	public enum Face { TOP, RIGHT, FRONT, LEFT, BACK }

	/** Colour for one pixel, or 0 to leave it as it is. */
	public interface Painter { int paint(Face f, int x, int y); }

	/** shopOnly items have level 1000 (they're sold in the item shop, not given by the pass). */
	public record Item(String id, String name, int level, boolean hat, Painter painter) {}

	public static final int SHOP = 1000;

	public static final List<Item> HATS = List.of(
		new Item("cap", "Squad Cap", 2, true, (f, x, y) -> switch (f) {
			case TOP -> y >= 6 && x > 0 && x < 7 && (x + y) % 5 == 0 ? 0xFF8FB8FF : 0xFF2F5FD0;
			case FRONT -> y == 0 ? 0xFF2F5FD0 : y == 1 ? (x == 3 || x == 4 ? 0xFFFFFFFF : 0xFF2F5FD0) : y == 2 ? 0xFF1C3C8A : 0;
			case LEFT, RIGHT, BACK -> y <= 1 ? 0xFF2F5FD0 : y == 2 && f == Face.BACK && x > 2 && x < 5 ? 0xFF1C3C8A : 0;
		}),
		new Item("headband", "Sport Headband", 6, true, (f, x, y) -> f == Face.TOP ? 0 : y == 1 ? 0xFFFF3B5C : y == 2 ? (x % 2 == 0 ? 0xFFFFFFFF : 0xFFFF3B5C) : 0),
		new Item("shades", "Cool Shades", 10, true, (f, x, y) -> switch (f) {
			case FRONT -> y == 3 && x >= 1 && x <= 6 ? 0xFF101014 : y == 4 && x >= 1 && x <= 6 && x != 3 && x != 4 ? (x == 1 || x == 5 ? 0xFF4A4A60 : 0xFF101014) : 0;
			case RIGHT -> y == 3 && x >= 3 ? 0xFF101014 : 0;
			case LEFT -> y == 3 && x <= 4 ? 0xFF101014 : 0;
			default -> 0;
		}),
		new Item("beanie", "Cozy Beanie", 15, true, (f, x, y) -> {
			if (f == Face.TOP) return (x == 3 || x == 4) && (y == 3 || y == 4) ? 0xFFFFFFFF : ((x + y) % 2 == 0 ? 0xFFD8304A : 0xFFC0263E);
			if (y <= 2) return (x + y) % 2 == 0 ? 0xFFD8304A : 0xFFC0263E;
			return y == 3 ? 0xFFF2E6E8 : 0;
		}),
		new Item("headphones", "DJ Headphones", 21, true, (f, x, y) -> switch (f) {
			case TOP -> y == 3 || y == 4 ? 0xFF1A1A22 : 0;
			case RIGHT, LEFT -> y >= 3 && y <= 6 && x >= 2 && x <= 5 ? ((x == 2 || x == 5 || y == 3 || y == 6) ? 0xFF3EE6FF : 0xFF1A1A22) : y < 3 && (x == 3 || x == 4) ? 0xFF1A1A22 : 0;
			default -> 0;
		}),
		new Item("pirate", "Pirate Bandana", 27, true, (f, x, y) -> {
			int red = (x * 3 + y * 5) % 7 == 0 ? 0xFFFFFFFF : 0xFFC42A2A;
			if (f == Face.TOP) return red;
			if (y <= 1) return red;
			if (f == Face.BACK && y <= 4 && (x == 3 || x == 4)) return 0xFFA01E1E; // the knot
			return 0;
		}),
		new Item("ninja", "Ninja Mask", 34, true, (f, x, y) -> {
			int dark = (x + y) % 3 == 0 ? 0xFF22222C : 0xFF1A1A22;
			if (f == Face.TOP || f == Face.BACK) return f == Face.BACK && y == 2 ? 0xFFC42A2A : dark;
			if (y == 2) return 0xFFC42A2A; // headband stripe
			return y <= 1 || y >= 5 ? dark : 0;
		}),
		new Item("visor", "Space Helmet", 42, true, (f, x, y) -> {
			int shell = (x + y) % 4 == 0 ? 0xFFDCE0EA : 0xFFF2F4F8;
			if (f == Face.FRONT) {
				if (y >= 2 && y <= 5 && x >= 1 && x <= 6) return x == 5 && y == 2 ? 0xE0FFFFFF : 0xB0208CC8; // glass, with a shine
				return shell;
			}
			return f == Face.TOP || y <= 6 ? shell : 0;
		}),
		new Item("crown", "Royal Crown", 60, true, (f, x, y) -> {
			if (f == Face.TOP) return 0;
			if (y == 2) return f == Face.FRONT && (x == 3 || x == 4) ? 0xFFE0203A : 0xFFFFC83A;
			if (y < 2) return x % 3 == 0 ? (y == 0 ? 0xFFFFE27A : 0xFFFFC83A) : 0;
			return 0;
		}),
		// ---- item shop ----
		new Item("flower", "Flower Crown", SHOP, true, (f, x, y) -> {
			if (f == Face.TOP || y != 1 && y != 2) return 0;
			int k = (x + (f.ordinal() * 3)) % 4;
			return y == 2 ? 0xFF3E8A3A : k == 0 ? 0xFFFF8AD8 : k == 2 ? 0xFFFFE14A : k == 1 ? 0xFF8FE8FF : 0xFF3E8A3A;
		}),
		new Item("chef", "Chef Hat", SHOP, true, (f, x, y) -> f == Face.TOP ? ((x + y) % 3 == 0 ? 0xFFE8E8EE : 0xFFFFFFFF) : y <= 3 ? (y == 3 ? 0xFFDADAE2 : 0xFFFFFFFF) : 0),
		new Item("bucket", "Bucket Hat", SHOP, true, (f, x, y) -> f == Face.TOP ? 0xFFE0B870 : y <= 1 ? 0xFFE0B870 : y == 2 ? 0xFFB8904E : 0),
		new Item("neonshades", "Neon Shades", SHOP, true, (f, x, y) -> switch (f) {
			case FRONT -> (y == 3 || y == 4) && x >= 1 && x <= 6 && !(y == 4 && (x == 3 || x == 4)) ? (y == 3 ? 0xFFFF3BF0 : 0xFF3EE6FF) : 0;
			case RIGHT -> y == 3 && x >= 3 ? 0xFFFF3BF0 : 0;
			case LEFT -> y == 3 && x <= 4 ? 0xFFFF3BF0 : 0;
			default -> 0;
		}),
		new Item("diamondcrown", "Diamond Crown", SHOP, true, (f, x, y) -> {
			if (f == Face.TOP) return 0;
			if (y == 2) return (x + f.ordinal()) % 3 == 0 ? 0xFFFFFFFF : 0xFF7FE8FF;
			if (y < 2) return x % 2 == 0 ? (y == 0 ? 0xFFDFFBFF : 0xFF5CD0F0) : 0;
			return 0;
		})
	);

	public static final List<Item> BACKS = List.of(
		new Item("backpack", "Adventure Pack", 5, false, (f, x, y) -> switch (f) {
			case BACK -> x >= 1 && x <= 6 && y >= 2 && y <= 10 ? (y == 6 ? 0xFF4A2E16 : y >= 7 && x >= 2 && x <= 5 ? 0xFF8A5A2E : 0xFF6E4422) : 0;
			case FRONT -> (x == 1 || x == 6) && y <= 7 ? 0xFF3A2410 : 0;
			default -> 0;
		}),
		new Item("scarf", "Winter Scarf", 13, false, (f, x, y) -> {
			int c = (x + y) % 4 < 2 ? 0xFFE03A3A : 0xFFF2F2F2;
			if (y <= 1) return c;
			if (f == Face.FRONT && x >= 5 && x <= 6 && y <= 6) return c; // the hanging end
			return 0;
		}),
		new Item("guitar", "Rock Guitar", 25, false, (f, x, y) -> switch (f) {
			case BACK -> {
				int nx = 6 - y / 2; // neck runs diagonally
				if (y <= 6 && (x == nx || x == nx + 1)) yield y <= 1 ? 0xFF2A1A0E : 0xFF6E4422;
				if (y >= 6 && y <= 11 && x >= 0 && x <= 5 && !(y == 6 && x == 0) && !(y == 11 && (x == 0 || x == 5))) yield (x == 2 && y == 8) || (x == 3 && y == 8) ? 0xFF1A1A1A : 0xFFE0402A;
				yield 0;
			}
			case FRONT -> x == y - 2 && y >= 2 && y <= 9 ? 0xFF1A1A1A : 0; // strap
			default -> 0;
		}),
		new Item("jetpack", "Jet Pack", 37, false, (f, x, y) -> switch (f) {
			case BACK -> (x >= 1 && x <= 2 || x >= 5 && x <= 6) ? (y >= 1 && y <= 8 ? (y == 1 ? 0xFFE0E4EC : 0xFFA8AEBA) : y == 9 ? 0xFFFFE14A : y == 10 ? 0xFFFF8A1E : 0)
				: (x == 3 || x == 4) && y >= 3 && y <= 6 ? 0xFF3A3E48 : 0;
			case FRONT -> (x == 1 || x == 6) && y <= 6 ? 0xFF3A3E48 : 0;
			default -> 0;
		}),
		new Item("wings", "Angel Wings", 48, false, (f, x, y) -> {
			if (f != Face.BACK) return 0;
			int dx = Math.min(x, 7 - x); // 0 at the edges, 3 in the middle
			if (y >= 1 && y <= 9 && y >= dx * 2 - 1 && dx < 3) return (y + x) % 3 == 0 ? 0xFFDDE6F5 : 0xFFFFFFFF;
			return 0;
		}),
		// ---- item shop ----
		new Item("sword", "Hero Sword", SHOP, false, (f, x, y) -> switch (f) {
			case BACK -> {
				int bx = y - 1; // blade runs corner to corner
				if (y == 2 && x >= 0 && x <= 3) yield 0xFFFFC83A;          // guard
				if (y < 2 && x == 1) yield 0xFF6E4422;                      // handle
				if (y >= 3 && y <= 10 && x == bx - 1) yield 0xFFDCE4F0;    // blade
				if (y >= 3 && y <= 10 && x == bx - 2) yield 0xFFA8B4C8;
				yield 0;
			}
			case FRONT -> x == 7 - (y - 2) && y >= 2 && y <= 9 ? 0xFF4A2E16 : 0;
			default -> 0;
		}),
		new Item("shell", "Turtle Shell", SHOP, false, (f, x, y) -> f == Face.BACK ? ((x == 0 || x == 7 || y == 0 || y == 11) ? 0xFF2A5A20
			: ((x / 2 + y / 3) % 2 == 0 ? 0xFF4EA03A : 0xFF3E8A2E)) : f == Face.FRONT && (x == 0 || x == 7) && y <= 8 ? 0xFF2A5A20 : 0),
		new Item("teddy", "Teddy Pack", SHOP, false, (f, x, y) -> {
			if (f != Face.BACK) return f == Face.FRONT && (x == 1 || x == 6) && y <= 6 ? 0xFF6E4422 : 0;
			if (y == 1 && (x == 1 || x == 6)) return 0xFF8A5A2E;                          // ears
			if (y >= 2 && y <= 10 && x >= 1 && x <= 6) {
				if (y == 4 && (x == 2 || x == 5)) return 0xFF1A1206;                     // eyes
				if (y == 6 && (x == 3 || x == 4)) return 0xFF2A1A0E;                     // nose
				return y >= 5 && y <= 7 && x >= 2 && x <= 5 ? 0xFFC89A6A : 0xFF9A6A3A;
			}
			return 0;
		}),
		new Item("goldwings", "Golden Wings", SHOP, false, (f, x, y) -> {
			if (f != Face.BACK) return 0;
			int dx = Math.min(x, 7 - x);
			if (y >= 1 && y <= 10 && y >= dx * 2 - 1 && dx < 3) return (y + x) % 3 == 0 ? 0xFFFFE27A : 0xFFFFC83A;
			return 0;
		})
	);

	public static Item byId(String id) {
		for (Item i : HATS) if (i.id.equals(id)) return i;
		for (Item i : BACKS) if (i.id.equals(id)) return i;
		return null;
	}

	public static String hatId() { return LobbyConfig.get("gearHat", ""); }
	public static String backId() { return LobbyConfig.get("gearBack", ""); }

	public static void equip(Item item, boolean on) {
		if (item == null) return;
		LobbyConfig.set(item.hat ? "gearHat" : "gearBack", on ? item.id : null);
	}

	// ---------------------------------------------------------------- painting

	/** Paints the hat and back item (ids may be empty) onto a copy of the skin. */
	public static byte[] paint(byte[] basePng, String hatId, String backId) throws IOException {
		BufferedImage base = ImageIO.read(new ByteArrayInputStream(basePng));
		BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
		if (base != null) {
			int h = Math.min(64, base.getHeight());
			for (int y = 0; y < h; y++) for (int x = 0; x < Math.min(64, base.getWidth()); x++) img.setRGB(x, y, base.getRGB(x, y));
			if (h == 32) legacyToModern(img);
		}
		Item hat = byId(hatId == null ? "" : hatId);
		if (hat != null) {
			face(img, hat, Face.TOP, 40, 0, 8, 8);
			face(img, hat, Face.RIGHT, 32, 8, 8, 8);
			face(img, hat, Face.FRONT, 40, 8, 8, 8);
			face(img, hat, Face.LEFT, 48, 8, 8, 8);
			face(img, hat, Face.BACK, 56, 8, 8, 8);
		}
		Item back = byId(backId == null ? "" : backId);
		if (back != null) {
			face(img, back, Face.FRONT, 20, 36, 8, 12);
			face(img, back, Face.BACK, 32, 36, 8, 12);
			face(img, back, Face.RIGHT, 16, 36, 4, 12);
			face(img, back, Face.LEFT, 28, 36, 4, 12);
		}
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(img, "png", out);
		return out.toByteArray();
	}

	private static void face(BufferedImage img, Item item, Face f, int x0, int y0, int w, int h) {
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int c = item.painter.paint(f, x, y);
				if (c != 0) img.setRGB(x0 + x, y0 + y, c);
			}
		}
	}

	/** Old 64x32 skins: copy the right arm/leg to the left ones so the 64x64 layout is complete. */
	private static void legacyToModern(BufferedImage img) {
		for (int y = 16; y < 32; y++) for (int x = 0; x < 16; x++) img.setRGB(16 + x, 32 + y, img.getRGB(x, y));
		for (int y = 16; y < 32; y++) for (int x = 40; x < 56; x++) img.setRGB(x - 8, 32 + y, img.getRGB(x, y));
	}
}
