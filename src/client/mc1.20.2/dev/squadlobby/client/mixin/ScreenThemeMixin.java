package dev.squadlobby.client.mixin;

import dev.squadlobby.client.theme.LoadingScreens;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * This version has one dirt background for everything outside a game: loading screens get your Squadfall
 * loading screen instead, other menus the Squadfall backdrop. In-game menus are untouched.
 */
@Mixin(Screen.class)
public abstract class ScreenThemeMixin {
	@Shadow public int width;
	@Shadow public int height;

	@Inject(method = "renderDirtBackground", at = @At("HEAD"), cancellable = true)
	private void squadlobby$themedBackdrop(GuiGraphics g, CallbackInfo ci) {
		Object self = this;
		if (self instanceof ConnectScreen || self instanceof ProgressScreen || self instanceof LevelLoadingScreen
			|| self instanceof ReceivingLevelScreen || self instanceof GenericDirtMessageScreen) {
			LoadingScreens.drawFull(g, self, width, height);
			ci.cancel();
		} else if (Minecraft.getInstance().level == null) {
			Theme.background(g, width, height, System.nanoTime() / 50_000_000f);
			ci.cancel();
		}
	}
}
