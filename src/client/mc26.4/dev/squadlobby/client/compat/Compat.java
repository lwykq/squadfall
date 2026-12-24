package dev.squadlobby.client.compat;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/** The few calls that differ between Minecraft versions (this copy: Minecraft 26.4). */
public final class Compat {
	private Compat() {}

	public static Screen optionsScreen(Screen parent) {
		return new OptionsScreen(parent, Minecraft.getInstance().options);
	}

	private static final Map<Identifier, TextureResources> TEXTURES = new HashMap<>();

	/** Puts a picture (skin, server icon, loading screen) on the graphics card under this name. */
	public static void texture(Identifier id, Supplier<String> label, NativeImage image) {
		try (image) {
			TextureResources texture = TextureResources.from2dImage(label, image);
			Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(texture));
			TextureResources old = TEXTURES.put(id, texture);
			if (old != null) old.close();
		}
	}
}
