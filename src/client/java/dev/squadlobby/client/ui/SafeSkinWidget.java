package dev.squadlobby.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.function.Supplier;

/**
 * Creates the 3D player preview, or returns null if the game hasn't loaded player models yet.
 * Some clients (e.g. Lunar) open the main menu before models are ready; screens then retry a moment later.
 */
public final class SafeSkinWidget {
	private SafeSkinWidget() {}

	public static PlayerSkinWidget create(int w, int h, Supplier<PlayerSkin> skin) {
		try {
			return new PlayerSkinWidget(w, h, Minecraft.getInstance().getEntityModels(), skin);
		} catch (RuntimeException notReadyYet) {
			return null;
		}
	}
}
