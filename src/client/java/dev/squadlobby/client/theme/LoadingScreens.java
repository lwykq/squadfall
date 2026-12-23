package dev.squadlobby.client.theme;

import com.mojang.blaze3d.platform.NativeImage;
import dev.squadlobby.client.LobbyConfig;
import dev.squadlobby.client.SquadLobbyClient;
import dev.squadlobby.client.party.PartyClient;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Loading screens shown while you join a server or world (and while saving). Pick one in the Locker:
 * match your theme, random, one of the premade scenes, or your own picture from
 * .minecraft/squadlobby/loading_screens (PNG or JPG).
 */
public final class LoadingScreens {
	private LoadingScreens() {}

	public record Option(String id, String name, boolean custom) {}

	private record Picture(Identifier tex, int w, int h) {}

	private static final List<Option> OPTIONS = new ArrayList<>();
	private static final java.util.Map<String, Picture> PICTURES = new java.util.HashMap<>();
	private static boolean loaded;
	private static Object lastConnect;
	private static String randomPick;
	private static final Random RNG = new Random();

	private static final String[] TIPS = {
		"Hit EMOTE in the lobby. Your squad sees it!",
		"Level up the free Squadfall Pass to unlock emotes, outfits and themes.",
		"In a game? Pause > SQUADFALL for your squad, chat and friends.",
		"Everyone hits READY and the whole squad drops in together.",
		"Change your loading screen in the LOCKER.",
		"Drop your own pictures in squadlobby/loading_screens.",
		"The leader can hand over the crown with the crown button.",
		"Press Enter in the lobby to chat with your squad.",
		"Add friends in FRIENDS to see when they're online.",
		"Every 15 minutes in a game gives XP and coins. With a squadmate: +50% XP.",
		"Your free DAILY SPIN is waiting in the lobby, top-left.",
		"Wishlist items in the SHOP and get a pop-up when they're on sale.",
		"Ready up for the next game from the pause menu: Esc > READY UP.",
		"Hats and back items go on top of any skin: LOCKER > HATS & BACK.",
		"Gift your friends something from the SHOP.",
	};

	public static Path folder() {
		return LobbyConfig.dir().resolve("loading_screens");
	}

	public static List<Option> options() {
		if (!loaded) reload();
		return OPTIONS;
	}

	public static void reload() {
		loaded = true;
		Minecraft mc = Minecraft.getInstance();
		for (Picture p : PICTURES.values()) mc.getTextureManager().release(p.tex);
		PICTURES.clear();
		OPTIONS.clear();
		OPTIONS.add(new Option("theme", "Match my theme", false));
		OPTIONS.add(new Option("random", "Random", false));
		OPTIONS.add(new Option("skydive", "Skydive", false));
		OPTIONS.add(new Option("neon", "Neon City", false));
		for (HolidayTheme t : HolidayTheme.values()) OPTIONS.add(new Option("scene:" + t.name(), t.displayName, false));
		try {
			Files.createDirectories(folder());
			try (DirectoryStream<Path> files = Files.newDirectoryStream(folder())) {
				for (Path file : files) {
					String n = file.getFileName().toString();
					String lower = n.toLowerCase(Locale.ROOT);
					if (!(lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg"))) continue;
					try {
						NativeImage img = readImage(file, lower);
						String safe = lower.replaceAll("[^a-z0-9_.-]", "_");
						Identifier id = Identifier.fromNamespaceAndPath(SquadLobbyClient.MOD_ID, "loading/" + safe);
						int w = img.getWidth(), h = img.getHeight();
						mc.getTextureManager().register(id, new DynamicTexture(() -> "squadfall loading screen " + n, img));
						PICTURES.put("file:" + n, new Picture(id, w, h));
						OPTIONS.add(new Option("file:" + n, n.substring(0, n.lastIndexOf('.')), true));
					} catch (Throwable e) {
						SquadLobbyClient.LOGGER.warn("Couldn't load loading screen picture {}", n, e);
					}
				}
			}
		} catch (Exception e) {
			SquadLobbyClient.LOGGER.warn("Couldn't scan loading screens folder", e);
		}
	}

	private static NativeImage readImage(Path file, String lower) throws Exception {
		if (lower.endsWith(".png")) {
			try (InputStream in = Files.newInputStream(file)) {
				return NativeImage.read(in);
			}
		}
		// JPG: convert to PNG with Java's built-in image reader
		java.awt.image.BufferedImage bi = javax.imageio.ImageIO.read(file.toFile());
		if (bi == null) throw new IllegalArgumentException("not an image");
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		javax.imageio.ImageIO.write(bi, "png", out);
		return NativeImage.read(out.toByteArray());
	}

	public static String selected() {
		return LobbyConfig.get("loadingScreen", "theme");
	}

	public static void select(String id) {
		LobbyConfig.set("loadingScreen", id);
	}

	public static String nameOf(String id) {
		for (Option o : options()) if (o.id.equals(id)) return o.name;
		return "Match my theme";
	}

	// ---------------------------------------------------------------- drawing

	/** Draws a loading screen picture (no text). Used full-screen and for the Locker thumbnails. */
	public static void drawPicture(GuiGraphicsExtractor g, String id, int w, int h, float time) {
		if (!loaded) reload();
		if (id.startsWith("file:")) {
			Picture p = PICTURES.get(id);
			if (p != null) { cover(g, p, w, h); return; }
			id = "theme";
		}
		switch (id) {
			case "skydive" -> skydive(g, w, h, time);
			case "neon" -> neon(g, w, h, time);
			default -> {
				HolidayTheme t = ThemeManager.current();
				if (id.startsWith("scene:")) {
					try { t = HolidayTheme.valueOf(id.substring(6)); } catch (IllegalArgumentException ignored) {}
				}
				if (!Scenes.draw(g, t, w, h, time)) Theme.background(g, w, h, time);
			}
		}
	}

	/** The full loading screen: picture, a soft shade, branding, a tip and who you're dropping in with. */
	public static void drawFull(GuiGraphicsExtractor g, Object screen, int w, int h) {
		float time = System.nanoTime() / 50_000_000f;
		String id = selected();
		if (screen instanceof net.minecraft.client.gui.screens.ConnectScreen && screen != lastConnect) {
			lastConnect = screen;
			randomPick = null; // a new join: new random pick
		}
		if (id.equals("random")) {
			if (randomPick == null) {
				List<Option> pool = new ArrayList<>();
				for (Option o : options()) if (!o.id.equals("random") && !o.id.equals("theme")) pool.add(o);
				randomPick = pool.isEmpty() ? "theme" : pool.get(RNG.nextInt(pool.size())).id;
			}
			id = randomPick;
		}
		drawPicture(g, id, w, h, time);

		Font font = Minecraft.getInstance().font;
		g.fillGradient(0, h - 70, w, h, 0x00000000, 0xC0000000);
		g.fillGradient(0, 0, w, 40, 0x90000000, 0x00000000);
		Theme.bigText(g, font, "SQUAD", 12, h - 30, 2f, Theme.ACCENT);
		Theme.bigText(g, font, "FALL", 12 + font.width("SQUAD") * 2 + 2, h - 30, 2f, 0xFFFFFFFF);
		String tip = TIPS[(int) ((System.currentTimeMillis() / 6000) % TIPS.length)];
		g.text(font, "TIP: " + tip, 12, h - 42, 0xFFDDDDEE, true);
		PartyClient.State s = PartyClient.state();
		if (s.inSquad()) {
			StringBuilder names = new StringBuilder();
			for (PartyClient.Member m : s.party().members()) { if (!names.isEmpty()) names.append(", "); names.append(m.name()); }
			String line = "DROPPING IN WITH: " + names;
			g.text(font, Theme.trim(font, line, w / 2), w - 12 - Math.min(font.width(line), w / 2), h - 24, Theme.ACTION, true);
		}
		// little spinner so it never looks frozen
		int sx = w - 22, sy = h - 46;
		for (int i = 0; i < 8; i++) {
			double a = i * Math.PI / 4 + (System.currentTimeMillis() / 120 % 8) * Math.PI / 4;
			int px = sx + (int) (Math.cos(a) * 6), py = sy + (int) (Math.sin(a) * 6);
			g.fill(px - 1, py - 1, px + 1, py + 1, ((0x40 + i * 0x1A) << 24) | 0xFFFFFF);
		}
	}

	private static void cover(GuiGraphicsExtractor g, Picture p, int w, int h) {
		float sa = w / (float) h, ia = p.w / (float) p.h;
		int srcW = p.w, srcH = p.h;
		float u = 0, v = 0;
		if (ia > sa) { srcW = (int) (p.h * sa); u = (p.w - srcW) / 2f; }
		else { srcH = (int) (p.w / sa); v = (p.h - srcH) / 2f; }
		g.blit(RenderPipelines.GUI_TEXTURED, p.tex, 0, 0, u, v, w, h, srcW, srcH, p.w, p.h);
	}

	// ---------------------------------------------------------------- premade scenes (our own pixel art)

	private static float rnd(int i, int salt) {
		int x = i * 374761393 + salt * 668265263;
		x = (x ^ (x >>> 13)) * 1274126177;
		return ((x ^ (x >>> 16)) & 0xFFFFFF) / (float) 0x1000000;
	}

	/** Bright sky, drifting clouds, a floating island far below and squad members gliding down. */
	static void skydive(GuiGraphicsExtractor g, int w, int h, float t) {
		g.fillGradient(0, 0, w, h * 2 / 3, 0xFF2E7BE6, 0xFF8FD3FF);
		g.fillGradient(0, h * 2 / 3, w, h, 0xFF8FD3FF, 0xFFCFEFFF);
		// sun
		int sunX = w * 4 / 5, sunY = h / 6;
		for (int r = 26; r > 0; r -= 2) {
			int a = r > 14 ? 0x18 : 0xFF;
			g.fill(sunX - r, sunY - r / 2, sunX + r, sunY + r / 2, (a << 24) | 0xFFF6C8);
			g.fill(sunX - r / 2, sunY - r, sunX + r / 2, sunY + r, (a << 24) | 0xFFF6C8);
		}
		// far island below
		int ix = w / 2 - w / 8, iy = h * 3 / 4, iw = w / 4;
		g.fill(ix, iy, ix + iw, iy + 6, 0xFF4FBF4A);
		g.fill(ix + 4, iy + 6, ix + iw - 4, iy + 14, 0xFF8A6A44);
		g.fill(ix + 12, iy + 14, ix + iw - 14, iy + 22, 0xFF6E5236);
		g.fill(ix + iw / 2 - 2, iy + 22, ix + iw / 2 + 2, h, 0x80BFE8FF); // waterfall
		for (int i = 0; i < 6; i++) { // trees
			int tx = ix + 8 + i * (iw - 16) / 6;
			g.fill(tx + 1, iy - 6, tx + 3, iy, 0xFF6E4A2A);
			g.fill(tx - 2, iy - 12, tx + 6, iy - 5, 0xFF2F8F3A);
		}
		// clouds, two layers drifting at different speeds
		for (int layer = 0; layer < 2; layer++) {
			for (int i = 0; i < 7; i++) {
				float sp = layer == 0 ? 0.15f : 0.4f;
				int cw = (int) (40 + rnd(i, 3 + layer) * 60) * (layer + 1) / 2 + 30;
				int cx = (int) ((rnd(i, 1 + layer) * (w + cw) + t * sp) % (w + cw)) - cw;
				int cy = (int) (h * (0.15f + 0.7f * rnd(i, 2 + layer * 7)));
				int col = layer == 0 ? 0xC0FFFFFF : 0xE8FFFFFF;
				g.fill(cx, cy, cx + cw, cy + 8, col);
				g.fill(cx + cw / 6, cy - 6, cx + cw * 4 / 5, cy, col);
				g.fill(cx + cw / 3, cy - 11, cx + cw * 3 / 5, cy - 6, col);
			}
		}
		// gliders: little players hanging under coloured canopies, swaying as they fall
		int[] canopy = {0xFFFF4D6D, 0xFFFFD54A, 0xFF7CFF4F, 0xFF4FE3FF};
		for (int i = 0; i < 4; i++) {
			float fall = (t * (0.5f + i * 0.08f) + rnd(i, 9) * h) % (h + 60) - 40;
			int gx = (int) (w * (0.2f + 0.2f * i) + 18 * Math.sin(t * 0.05 + i));
			int gy = (int) fall;
			int c = canopy[i];
			g.fill(gx - 12, gy, gx + 12, gy + 3, c);
			g.fill(gx - 9, gy - 2, gx + 9, gy, c);
			g.fill(gx - 11, gy + 3, gx - 10, gy + 12, 0x90FFFFFF);
			g.fill(gx + 10, gy + 3, gx + 11, gy + 12, 0x90FFFFFF);
			g.fill(gx - 2, gy + 10, gx + 2, gy + 14, 0xFFE0B48A); // head
			g.fill(gx - 3, gy + 14, gx + 3, gy + 20, 0xFF3C7DD9); // body
			g.fill(gx - 3, gy + 20, gx, gy + 24, 0xFF2C3E73);
			g.fill(gx, gy + 20, gx + 3, gy + 24, 0xFF2C3E73);
		}
		// speed lines
		for (int i = 0; i < 18; i++) {
			int lx = (int) (rnd(i, 21) * w);
			int ly = (int) ((rnd(i, 22) * h - t * 3.5f) % h + h) % h;
			g.fill(lx, ly, lx + 1, ly + 10, 0x40FFFFFF);
		}
	}

	/** Night skyline with lit windows, a glowing sun and a scrolling grid floor. */
	static void neon(GuiGraphicsExtractor g, int w, int h, float t) {
		int horizon = h * 3 / 5;
		g.fillGradient(0, 0, w, horizon, 0xFF0B0420, 0xFF3A0F5C);
		// stars
		for (int i = 0; i < 50; i++) {
			int x = (int) (rnd(i, 1) * w), y = (int) (rnd(i, 2) * horizon * 0.7f);
			if (Math.sin(t * 0.07 + i) > 0.2) g.fill(x, y, x + 1, y + 1, 0xC0FFFFFF);
		}
		// striped sun
		int cx = w / 2, sr = Math.min(w, h) / 6, sy = horizon - sr / 2;
		for (int dy = -sr; dy <= 0; dy++) {
			if ((dy / 3) % 3 == 0 && dy < -sr / 3) continue;
			int half = (int) Math.sqrt(sr * sr - dy * dy);
			int col = Theme.mix(0xFFFFE15A, 0xFFFF3D9A, (dy + sr) / (float) sr);
			g.fill(cx - half, sy + dy, cx + half, sy + dy + 1, col);
		}
		// skyline
		for (int i = 0; i < 22; i++) {
			int bw = 14 + (int) (rnd(i, 5) * 26);
			int bx = (int) (rnd(i, 6) * (w + 20)) - 10;
			int bh = (int) (h * (0.08f + rnd(i, 7) * 0.28f));
			int top = horizon - bh;
			g.fill(bx, top, bx + bw, horizon, 0xFF140A2A);
			g.fill(bx, top, bx + bw, top + 1, 0xFF6A2DB8);
			for (int wy = top + 4; wy < horizon - 3; wy += 5) {
				for (int wx = bx + 3; wx < bx + bw - 3; wx += 5) {
					int k = wx * 31 + wy * 17;
					boolean on = rnd(k, (int) (t / 40)) > 0.55f;
					if (on) g.fill(wx, wy, wx + 2, wy + 2, (k & 1) == 0 ? 0xFFFF6AD5 : 0xFF57E8FF);
				}
			}
		}
		// grid floor
		g.fillGradient(0, horizon, w, h, 0xFF2A0846, 0xFF0B0420);
		g.fill(0, horizon, w, horizon + 1, 0xFFFF6AD5);
		float scroll = (t * 0.6f) % 12;
		for (int k = 1; k < 30; k++) {
			float z = k * 12 - scroll;
			if (z <= 0) continue;
			int y = horizon + (int) (900 / (z + 30)) * (h - horizon) / 30;
			if (y >= h) continue;
			g.fill(0, y, w, y + 1, 0x90FF6AD5);
		}
		for (int k = -12; k <= 12; k++) {
			int x0 = cx + k * 8, x1 = cx + k * w / 6;
			for (int s = 0; s < 20; s++) {
				float f = s / 20f;
				int x = (int) (x0 + (x1 - x0) * f), y = horizon + (int) ((h - horizon) * f);
				g.fill(x, y, x + 1, y + (h - horizon) / 20 + 1, 0x70FF6AD5);
			}
		}
	}
}
