package dev.squadlobby.client.skins;

import net.minecraft.client.Minecraft;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Changes the skin on your real Minecraft account through Minecraft's official
 * skin endpoint, using the login session the game already has.
 */
public final class SkinUploader {
	private SkinUploader() {}

	private static final URI ENDPOINT = URI.create("https://api.minecraftservices.com/minecraft/profile/skins");
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();

	/** Completes with null on success, or an error message to show the player. */
	public static CompletableFuture<String> upload(byte[] png, boolean slim) {
		String token = Minecraft.getInstance().getUser().getAccessToken();
		if (token == null || token.isBlank() || token.length() < 20) {
			return CompletableFuture.completedFuture("You're not signed in to a Microsoft account, so the skin can't be saved.");
		}

		String boundary = "----SquadLobby" + UUID.randomUUID().toString().replace("-", "");
		ByteArrayOutputStream body = new ByteArrayOutputStream();
		write(body, "--" + boundary + "\r\n"
			+ "Content-Disposition: form-data; name=\"variant\"\r\n\r\n"
			+ (slim ? "slim" : "classic") + "\r\n");
		write(body, "--" + boundary + "\r\n"
			+ "Content-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\n"
			+ "Content-Type: image/png\r\n\r\n");
		body.writeBytes(png);
		write(body, "\r\n--" + boundary + "--\r\n");

		HttpRequest request = HttpRequest.newBuilder(ENDPOINT)
			.timeout(Duration.ofSeconds(30))
			.header("Authorization", "Bearer " + token)
			.header("Content-Type", "multipart/form-data; boundary=" + boundary)
			.POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
			.build();

		return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString())
			.thenApply(resp -> {
				int code = resp.statusCode();
				if (code >= 200 && code < 300) return null;
				if (code == 401) return "Sign-in expired. Restart the launcher and try again.";
				if (code == 429) return "Too many skin changes. Wait a minute and try again.";
				if (code == 400) return "Minecraft rejected that skin (it must be a valid 64x64 PNG).";
				return "Skin change failed (HTTP " + code + ").";
			})
			.exceptionally(e -> "Couldn't reach Minecraft's servers: " + e.getMessage());
	}

	private static void write(ByteArrayOutputStream out, String s) {
		out.writeBytes(s.getBytes(StandardCharsets.UTF_8));
	}
}
