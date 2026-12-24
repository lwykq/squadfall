package dev.squadlobby.client.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** The few calls that differ between Minecraft versions (this copy: Minecraft 1.21.8). */
public final class Compat {
	private Compat() {}

	public static Screen optionsScreen(Screen parent) {
		return new OptionsScreen(parent, Minecraft.getInstance().options);
	}

	public static PlayerSkin skin(ResourceLocation texture, PlayerSkin.Model model) {
		return new PlayerSkin(texture, null, null, null, model, false);
	}

	/** Leaves the world or server the same way as the pause menu's button. */
	public static void leaveWorld(Minecraft mc, Component reason) {
		PauseScreen.disconnectFromWorld(mc, reason);
	}
}
