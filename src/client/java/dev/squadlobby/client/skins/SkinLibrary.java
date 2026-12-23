package dev.squadlobby.client.skins;

import com.mojang.blaze3d.platform.NativeImage;
import dev.squadlobby.client.LobbyConfig;
import dev.squadlobby.client.SquadLobbyClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Skins you can pick in the Locker: the built-in Minecraft skins plus any 64x64 PNG
 * dropped into .minecraft/squadlobby/skins/.
 */
public final class SkinLibrary {
	private SkinLibrary() {}

	private static final String[] DEFAULTS = {"steve", "alex", "ari", "efe", "kai", "makena", "noor", "sunny", "zuri"};

	public static final class Entry {
		public final String key;
		public final String name;
		public final boolean builtin;
		private final Path file;                // custom skins only
		private final Identifier customTexture; // custom skins only
		private byte[] png;                     // Squadfall Pass outfits (made in memory)
		public int level;                       // level needed (outfits), 0 = always yours
		private boolean slim;

		Entry(String key, String name, boolean builtin, Path file, Identifier customTexture) {
			this.key = key;
			this.name = name;
			this.builtin = builtin;
			this.file = file;
			this.customTexture = customTexture;
		}

		public boolean isOutfit() { return key.startsWith("outfit:"); }

		public String outfitId() { return isOutfit() ? key.substring("outfit:".length()) : ""; }

		/** Pass outfit you haven't reached yet, or an item shop outfit you haven't bought. */
		public boolean locked() {
			return isOutfit() && !dev.squadlobby.client.Progression.has(dev.squadlobby.client.Progression.Kind.OUTFIT, outfitId(), level);
		}

		public boolean shopOnly() { return level >= Outfits.SHOP; }

		private Identifier builtinPath(PlayerModelType model) {
			String folder = model == PlayerModelType.SLIM ? "slim" : "wide";
			return Identifier.withDefaultNamespace("entity/player/" + folder + "/" + key.substring("builtin:".length()));
		}

		public PlayerSkin skin(PlayerModelType model) {
			ClientAsset.Texture tex = builtin
				? new ClientAsset.ResourceTexture(builtinPath(model))
				: new ClientAsset.ResourceTexture(customTexture, customTexture);
			return PlayerSkin.insecure(tex, null, null, model);
		}

		/** Texture to draw the skin's face from in the Locker grid. */
		public Identifier texture(PlayerModelType model) {
			return builtin ? builtinPath(model).withPath(p -> "textures/" + p + ".png") : customTexture;
		}

		/** Raw PNG bytes to upload to the account. */
		public byte[] pngBytes(PlayerModelType model) throws IOException {
			if (png != null) return png;
			if (!builtin) return Files.readAllBytes(file);
			Identifier path = builtinPath(model).withPath(p -> "textures/" + p + ".png");
			try (InputStream in = Minecraft.getInstance().getResourceManager().open(path)) {
				return in.readAllBytes();
			}
		}

		public PlayerModelType defaultModel() {
			if (png != null) return slim ? PlayerModelType.SLIM : PlayerModelType.WIDE;
			if (builtin) return key.endsWith("alex") || key.endsWith("noor") || key.endsWith("sunny") ? PlayerModelType.SLIM : PlayerModelType.WIDE;
			return name.toLowerCase(Locale.ROOT).contains("slim") ? PlayerModelType.SLIM : PlayerModelType.WIDE;
		}
	}

	private static final List<Entry> ENTRIES = new ArrayList<>();
	private static final List<Identifier> REGISTERED = new ArrayList<>();

	public static List<Entry> all() {
		return ENTRIES;
	}

	public static Entry byKey(String key) {
		for (Entry e : ENTRIES) if (e.key.equals(key)) return e;
		return null;
	}

	public static void reload() {
		Minecraft mc = Minecraft.getInstance();
		for (Identifier id : REGISTERED) mc.getTextureManager().release(id);
		REGISTERED.clear();
		ENTRIES.clear();

		for (String d : DEFAULTS) {
			ENTRIES.add(new Entry("builtin:" + d, capitalize(d), true, null, null));
		}

		addOutfits(mc);
		// Squadfall Pass outfits first in the Locker so they're easy to find
		List<Entry> outfits = new ArrayList<>();
		for (Entry e : ENTRIES) if (e.isOutfit()) outfits.add(e);
		ENTRIES.removeAll(outfits);
		ENTRIES.addAll(0, outfits);

		Path dir = LobbyConfig.skinsDir();
		try {
			Files.createDirectories(dir);
			try (DirectoryStream<Path> files = Files.newDirectoryStream(dir, "*.png")) {
				for (Path file : files) {
					String fileName = file.getFileName().toString();
					String base = fileName.substring(0, fileName.length() - 4);
					try (InputStream in = Files.newInputStream(file)) {
						NativeImage img = NativeImage.read(in);
						if (img.getWidth() != 64 || img.getHeight() != 64) {
							SquadLobbyClient.LOGGER.warn("Skipping {}: skins must be 64x64 (got {}x{})", fileName, img.getWidth(), img.getHeight());
							img.close();
							continue;
						}
						String safe = base.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
						Identifier id = Identifier.fromNamespaceAndPath(SquadLobbyClient.MOD_ID, "skins/" + safe);
						mc.getTextureManager().register(id, new DynamicTexture(() -> "squadlobby skin " + fileName, img));
						REGISTERED.add(id);
						ENTRIES.add(new Entry("file:" + fileName, base, false, file, id));
					} catch (IOException e) {
						SquadLobbyClient.LOGGER.warn("Could not read skin {}", fileName, e);
					}
				}
			}
		} catch (IOException e) {
			SquadLobbyClient.LOGGER.warn("Could not scan skins folder", e);
		}
	}

	private static boolean outfitsFromRealSkin;

	/** Squadfall Pass outfits, painted over your own skin (or Steve until your skin has loaded). */
	private static void addOutfits(Minecraft mc) {
		byte[] base;
		boolean slim = false;
		SkinFetcher.Fetched real = SkinFetcher.get(mc.getUser().getProfileId());
		outfitsFromRealSkin = real != null;
		try {
			if (real != null) { base = real.png(); slim = real.slim(); }
			else base = byKey("builtin:steve").pngBytes(PlayerModelType.WIDE);
		} catch (Exception e) {
			SquadLobbyClient.LOGGER.debug("no base skin for outfits", e);
			return;
		}
		for (Outfits.Outfit o : Outfits.ALL) {
			try {
				byte[] png = Outfits.paint(o, base);
				NativeImage img = NativeImage.read(png);
				Identifier id = Identifier.fromNamespaceAndPath(SquadLobbyClient.MOD_ID, "outfits/" + o.id());
				mc.getTextureManager().register(id, new DynamicTexture(() -> "squadfall outfit " + o.id(), img));
				REGISTERED.add(id);
				Entry e = new Entry("outfit:" + o.id(), o.name(), false, null, id);
				e.png = png;
				e.level = o.level();
				e.slim = slim;
				ENTRIES.add(e);
			} catch (Exception e) {
				SquadLobbyClient.LOGGER.warn("Could not make outfit {}", o.id(), e);
			}
		}
	}

	/** Re-paint the outfits once your real skin has loaded (they start out on Steve). */
	public static void refreshOutfits() {
		if (!outfitsFromRealSkin && SkinFetcher.get(Minecraft.getInstance().getUser().getProfileId()) != null) {
			reload();
			inGameKey = null;
		}
	}

	/** What the lobby should show on your character right now. */
	public static Supplier<PlayerSkin> lobbySkin() {
		Minecraft mc = Minecraft.getInstance();
		Supplier<PlayerSkin> account = mc.getSkinManager().createLookup(mc.getGameProfile(), false);
		return () -> {
			PlayerSkin geared = gearedSkin();
			if (geared != null) return geared;
			String key = LobbyConfig.get("equippedSkin", null);
			if (key != null) {
				Entry e = byKey(key);
				if (e != null) {
					PlayerModelType model = "slim".equals(LobbyConfig.get("equippedModel", "wide")) ? PlayerModelType.SLIM : PlayerModelType.WIDE;
					return e.skin(model);
				}
			}
			// no Locker skin: your real Minecraft skin (the menu has no server to hand it to us, so fetch it)
			SkinFetcher.Fetched real = SkinFetcher.get(mc.getUser().getProfileId());
			return real != null ? real.skin() : account.get();
		};
	}

	/** The skin you'd show the squad right now: the Locker one, or your real account skin. Null until known. */
	public static @org.jspecify.annotations.Nullable SharedSkin currentForSquad() {
		Composed c = composed();
		if (c != null) return new SharedSkin(c.png, c.slim);
		String key = LobbyConfig.get("equippedSkin", null);
		if (key != null) {
			Entry e = byKey(key);
			if (e != null) {
				boolean slim = "slim".equals(LobbyConfig.get("equippedModel", "wide"));
				try {
					return new SharedSkin(e.pngBytes(slim ? PlayerModelType.SLIM : PlayerModelType.WIDE), slim);
				} catch (IOException ignored) {
				}
			}
		}
		SkinFetcher.Fetched real = SkinFetcher.get(Minecraft.getInstance().getUser().getProfileId());
		return real != null ? new SharedSkin(real.png(), real.slim()) : null;
	}

	public record SharedSkin(byte[] png, boolean slim) {}

	/** The Locker skin to wear in-game too, or null to use your normal account skin. */
	public static @org.jspecify.annotations.Nullable PlayerSkin equippedInGame() {
		PlayerSkin geared = gearedSkin();
		if (geared != null) return geared;
		String key = LobbyConfig.get("equippedSkin", null);
		if (key == null) return null;
		String cacheKey = key + "|" + LobbyConfig.get("equippedModel", "wide") + "|" + ENTRIES.size();
		if (cacheKey.equals(inGameKey)) return inGameSkin; // called every frame in-game: keep it cheap
		if (ENTRIES.isEmpty()) reload();
		Entry e = byKey(key);
		inGameKey = cacheKey;
		inGameSkin = e == null ? null : e.skin("slim".equals(LobbyConfig.get("equippedModel", "wide")) ? PlayerModelType.SLIM : PlayerModelType.WIDE);
		return inGameSkin;
	}

	private static String inGameKey;
	private static PlayerSkin inGameSkin;

	// ---------------------------------------------------------------- hats and back items

	private record Composed(String key, byte[] png, boolean slim) {}

	private static final Object GEAR_LOCK = new Object();
	private static Composed lastComposed;
	private static String myTexKey;
	private static PlayerSkin mySkin;

	/** The skin you wear before hats/back items: your Locker pick, else your real skin. Null until known. */
	private static @org.jspecify.annotations.Nullable SharedSkin baseSkin(String entryKey, PlayerModelType forcedModel) {
		String key = entryKey != null ? entryKey : LobbyConfig.get("equippedSkin", null);
		if (key != null && !key.isEmpty()) { // ("" = your real skin)
			Entry e = byKey(key);
			if (e != null) {
				boolean slim = forcedModel != null ? forcedModel == PlayerModelType.SLIM
					: entryKey != null ? e.defaultModel() == PlayerModelType.SLIM : "slim".equals(LobbyConfig.get("equippedModel", "wide"));
				try { return new SharedSkin(e.pngBytes(slim ? PlayerModelType.SLIM : PlayerModelType.WIDE), slim); } catch (IOException ignored) {}
			}
		}
		SkinFetcher.Fetched real = SkinFetcher.get(Minecraft.getInstance().getUser().getProfileId());
		if (real != null) return new SharedSkin(real.png(), real.slim());
		Entry steve = byKey("builtin:steve");
		try { return steve == null ? null : new SharedSkin(steve.pngBytes(PlayerModelType.WIDE), false); } catch (IOException e) { return null; }
	}

	/** Your skin with your hat/back item painted on, or null if you aren't wearing any. */
	private static @org.jspecify.annotations.Nullable Composed composed() {
		return compose(null, Gear.hatId(), Gear.backId(), false);
	}

	private static Composed compose(String entryKey, String hat, String back, boolean preview) {
		if (hat.isEmpty() && back.isEmpty() && !preview) return null;
		SkinFetcher.Fetched real = SkinFetcher.get(Minecraft.getInstance().getUser().getProfileId());
		String key = (entryKey != null ? entryKey : LobbyConfig.get("equippedSkin", "") + "|" + LobbyConfig.get("equippedModel", "wide"))
			+ "|" + hat + "|" + back + "|" + (real == null ? 0 : System.identityHashCode(real)) + "|" + ENTRIES.size();
		synchronized (GEAR_LOCK) {
			if (!preview && lastComposed != null && lastComposed.key.equals(key)) return lastComposed;
			SharedSkin base = baseSkin(entryKey, null);
			if (base == null) return null;
			try {
				Composed c = new Composed(key, Gear.paint(base.png(), hat, back), base.slim());
				if (!preview) lastComposed = c;
				return c;
			} catch (IOException e) {
				SquadLobbyClient.LOGGER.debug("could not paint gear", e);
				return null;
			}
		}
	}

	/** Your geared skin as a texture (render thread only), or null if no gear. */
	private static @org.jspecify.annotations.Nullable PlayerSkin gearedSkin() {
		if (Gear.hatId().isEmpty() && Gear.backId().isEmpty()) return null;
		Composed c = composed();
		if (c == null) return null;
		if (c.key.equals(myTexKey) && mySkin != null) return mySkin;
		mySkin = register("gear/me", c);
		myTexKey = c.key;
		return mySkin;
	}

	/**
	 * A try-on skin for the shop and the Locker: an outfit/skin (null = what you wear now) with these hat and
	 * back item ids (empty = none). Render thread only.
	 */
	public static @org.jspecify.annotations.Nullable PlayerSkin preview(String entryKey, String hat, String back) {
		return preview("preview", entryKey, hat, back);
	}

	private static final java.util.Map<String, String> SLOT_KEYS = new java.util.HashMap<>();
	private static final java.util.Map<String, PlayerSkin> SLOT_SKINS = new java.util.HashMap<>();

	/** Like preview(), with its own texture per slot, so several can show at once (loadouts). entryKey "" = your real skin. */
	public static @org.jspecify.annotations.Nullable PlayerSkin preview(String slot, String entryKey, String hat, String back) {
		SkinFetcher.Fetched real = SkinFetcher.get(Minecraft.getInstance().getUser().getProfileId());
		String key = entryKey + "|" + LobbyConfig.get("equippedSkin", "") + "|" + hat + "|" + back + "|" + (real == null ? 0 : System.identityHashCode(real)) + "|" + ENTRIES.size();
		if (key.equals(SLOT_KEYS.get(slot)) && SLOT_SKINS.get(slot) != null) return SLOT_SKINS.get(slot);
		Composed c = compose(entryKey, hat, back, true);
		if (c == null) return null;
		PlayerSkin skin = register("gear/" + slot, c);
		SLOT_SKINS.put(slot, skin);
		SLOT_KEYS.put(slot, key);
		return skin;
	}

	private static PlayerSkin register(String path, Composed c) {
		try {
			NativeImage img = NativeImage.read(c.png);
			Identifier id = Identifier.fromNamespaceAndPath(SquadLobbyClient.MOD_ID, path);
			Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "squadfall " + path, img));
			return PlayerSkin.insecure(new ClientAsset.ResourceTexture(id, id), null, null, c.slim ? PlayerModelType.SLIM : PlayerModelType.WIDE);
		} catch (IOException e) {
			SquadLobbyClient.LOGGER.debug("could not load gear skin", e);
			return null;
		}
	}

	/** Forget cached gear skins (after equipping something). */
	public static void gearChanged() {
		synchronized (GEAR_LOCK) { lastComposed = null; }
		myTexKey = null;
		inGameKey = null;
	}

	private static String capitalize(String s) {
		return Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}
}
