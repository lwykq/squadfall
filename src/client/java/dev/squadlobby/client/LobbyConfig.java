package dev.squadlobby.client;

import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Tiny persisted settings in .minecraft/squadlobby/lobby.properties. */
public final class LobbyConfig {
	private LobbyConfig() {}

	private static final Properties PROPS = new Properties();
	private static boolean loaded;

	public static Path dir() {
		return Minecraft.getInstance().gameDirectory.toPath().resolve(SquadLobbyClient.MOD_ID);
	}

	public static Path skinsDir() {
		return dir().resolve("skins");
	}

	private static Path file() {
		return dir().resolve("lobby.properties");
	}

	public static synchronized void load() {
		if (loaded) return;
		loaded = true;
		try {
			Files.createDirectories(skinsDir());
			if (Files.exists(file())) {
				try (Reader r = Files.newBufferedReader(file())) {
					PROPS.load(r);
				}
			}
		} catch (IOException e) {
			SquadLobbyClient.LOGGER.warn("Could not load lobby config", e);
		}
	}

	public static synchronized String get(String key, String def) {
		load();
		return PROPS.getProperty(key, def);
	}

	/** Every setting whose key starts with `prefix`, keyed by the rest of the key. */
	public static synchronized java.util.Map<String, String> withPrefix(String prefix) {
		load();
		java.util.Map<String, String> out = new java.util.HashMap<>();
		for (String k : PROPS.stringPropertyNames()) if (k.startsWith(prefix)) out.put(k.substring(prefix.length()), PROPS.getProperty(k));
		return out;
	}

	public static synchronized void set(String key, String value) {
		load();
		if (value == null) PROPS.remove(key); else PROPS.setProperty(key, value);
		try (Writer w = Files.newBufferedWriter(file())) {
			PROPS.store(w, "Squadfall settings");
		} catch (IOException e) {
			SquadLobbyClient.LOGGER.warn("Could not save lobby config", e);
		}
	}
}
