package dev.squadlobby.client.skins;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import dev.squadlobby.client.SquadLobbyClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Real Minecraft skins by player id, straight from Mojang's public profile service (the same place the
 * game gets them when you join a server). Used for your own lobby character, squadmates and friend faces,
 * because a bare name + id has no skin attached until a server sends it.
 */
public final class SkinFetcher {
	private SkinFetcher() {}

	public record Fetched(byte[] png, boolean slim, PlayerSkin skin, Identifier texture) {}

	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
		.followRedirects(HttpClient.Redirect.NORMAL).build();
	private static final Map<UUID, Fetched> DONE = new ConcurrentHashMap<>();
	private static final Map<UUID, CompletableFuture<Fetched>> PENDING = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> FAILED = new ConcurrentHashMap<>();

	/** The skin if we already have it; otherwise starts fetching it and returns null for now. */
	public static @Nullable Fetched get(UUID id) {
		if (id == null) return null;
		Fetched f = DONE.get(id);
		if (f == null) fetch(id);
		return f;
	}

	public static CompletableFuture<Fetched> fetch(UUID id) {
		Fetched done = DONE.get(id);
		if (done != null) return CompletableFuture.completedFuture(done);
		Long failedAt = FAILED.get(id);
		if (failedAt != null && System.currentTimeMillis() - failedAt < 120_000) return CompletableFuture.completedFuture(null);
		return PENDING.computeIfAbsent(id, u -> CompletableFuture.supplyAsync(() -> download(u))
			.thenCompose(SkinFetcher::register)
			.whenComplete((f, e) -> {
				PENDING.remove(u);
				if (f != null) DONE.put(u, f);
				else FAILED.put(u, System.currentTimeMillis());
			}));
	}

	private record Raw(UUID id, byte[] png, boolean slim) {}

	private static @Nullable Raw download(UUID id) {
		try {
			String url = "https://sessionserver.mojang.com/session/minecraft/profile/" + id.toString().replace("-", "");
			HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10)).GET().build(),
				HttpResponse.BodyHandlers.ofString());
			if (r.statusCode() != 200) return null;
			JsonObject profile = JsonParser.parseString(r.body()).getAsJsonObject();
			for (var p : profile.getAsJsonArray("properties")) {
				JsonObject prop = p.getAsJsonObject();
				if (!"textures".equals(prop.get("name").getAsString())) continue;
				String json = new String(Base64.getDecoder().decode(prop.get("value").getAsString()), StandardCharsets.UTF_8);
				JsonObject tex = JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("textures");
				if (tex == null || !tex.has("SKIN")) return null; // default skin
				JsonObject skin = tex.getAsJsonObject("SKIN");
				boolean slim = skin.has("metadata") && "slim".equals(skin.getAsJsonObject("metadata").get("model").getAsString());
				String skinUrl = skin.get("url").getAsString().replace("http://", "https://");
				if (!"textures.minecraft.net".equals(URI.create(skinUrl).getHost())) return null;
				HttpResponse<byte[]> img = HTTP.send(HttpRequest.newBuilder(URI.create(skinUrl)).timeout(Duration.ofSeconds(10)).GET().build(),
					HttpResponse.BodyHandlers.ofByteArray());
				if (img.statusCode() != 200) return null;
				return new Raw(id, img.body(), slim);
			}
		} catch (Exception e) {
			SquadLobbyClient.LOGGER.debug("skin fetch failed for {}", id, e);
		}
		return null;
	}

	private static CompletableFuture<Fetched> register(@Nullable Raw raw) {
		if (raw == null) return CompletableFuture.completedFuture(null);
		CompletableFuture<Fetched> out = new CompletableFuture<>();
		Minecraft.getInstance().execute(() -> {
			try {
				out.complete(registerNow(raw.id, raw.png, raw.slim, "account_skins/"));
			} catch (Exception e) {
				out.complete(null);
			}
		});
		return out;
	}

	/** A PNG the size of a Minecraft skin (64x64, or 64x32 for old ones)? Checked before decoding: a huge picture could crash the game. */
	public static boolean isSkin(byte[] png) {
		if (png.length < 33 || png.length > 64 * 1024) return false;
		java.nio.ByteBuffer b = java.nio.ByteBuffer.wrap(png);
		if (b.getLong(0) != 0x89504E470D0A1A0AL || b.getInt(12) != 0x49484452) return false; // PNG, starting with its size
		int w = b.getInt(16), h = b.getInt(20);
		return w == 64 && (h == 64 || h == 32);
	}

	/** Turns PNG bytes into a skin texture (render thread only). */
	public static Fetched registerNow(UUID id, byte[] png, boolean slim, String folder) throws java.io.IOException {
		if (!isSkin(png)) throw new java.io.IOException("not a Minecraft skin");
		NativeImage img = NativeImage.read(png);
		if (img.getHeight() == 32) img = upgradeLegacy(img);
		Identifier tex = Identifier.fromNamespaceAndPath(SquadLobbyClient.MOD_ID, folder + id.toString().replace("-", ""));
		NativeImage finalImg = img;
		Minecraft.getInstance().getTextureManager().register(tex, new DynamicTexture(() -> "squadfall skin " + id, finalImg));
		PlayerSkin skin = PlayerSkin.insecure(new ClientAsset.ResourceTexture(tex, tex), null, null,
			slim ? PlayerModelType.SLIM : PlayerModelType.WIDE);
		return new Fetched(png, slim, skin, tex);
	}

	/** Old 64x32 skins: copy the right arm/leg to the left side like the game does. */
	private static NativeImage upgradeLegacy(NativeImage old) {
		NativeImage n = new NativeImage(64, 64, true);
		n.copyFrom(old);
		old.close();
		n.fillRect(0, 32, 64, 32, 0);
		n.copyRect(4, 16, 16, 32, 4, 4, true, false);
		n.copyRect(8, 16, 16, 32, 4, 4, true, false);
		n.copyRect(0, 20, 24, 32, 4, 12, true, false);
		n.copyRect(4, 20, 16, 32, 4, 12, true, false);
		n.copyRect(8, 20, 8, 32, 4, 12, true, false);
		n.copyRect(12, 20, 16, 32, 4, 12, true, false);
		n.copyRect(44, 16, -8, 32, 4, 4, true, false);
		n.copyRect(48, 16, -8, 32, 4, 4, true, false);
		n.copyRect(40, 20, 0, 32, 4, 12, true, false);
		n.copyRect(44, 20, -8, 32, 4, 12, true, false);
		n.copyRect(48, 20, -16, 32, 4, 12, true, false);
		n.copyRect(52, 20, -8, 32, 4, 12, true, false);
		return n;
	}
}
