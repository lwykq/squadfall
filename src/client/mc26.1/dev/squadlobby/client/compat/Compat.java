package dev.squadlobby.client.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;

/** The few calls that differ between Minecraft versions (this copy: Minecraft 26.1). */
public final class Compat {
	private Compat() {}

	public static Screen optionsScreen(Screen parent) {
		return new OptionsScreen(parent, Minecraft.getInstance().options, false);
	}
}