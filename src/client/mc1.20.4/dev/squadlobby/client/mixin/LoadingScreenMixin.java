package dev.squadlobby.client.mixin;

import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** ScreenThemeMixin draws the loading screens in this version; only "create world" paints its own dirt. */
public final class LoadingScreenMixin {
	private LoadingScreenMixin() {}

	@Mixin(LevelLoadingScreen.class)
	public abstract static class Base {}

	@Mixin(ReceivingLevelScreen.class)
	public abstract static class Level {}

	@Mixin(CreateWorldScreen.class)
	public abstract static class Message extends Screen {
		protected Message(Component title) { super(title); }

		@Inject(method = "renderDirtBackground", at = @At("HEAD"), cancellable = true)
		private void squadlobby$themedBackdrop(GuiGraphics g, CallbackInfo ci) {
			if (Minecraft.getInstance().level != null) return;
			Theme.background(g, width, height, System.nanoTime() / 50_000_000f);
			ci.cancel();
		}
	}
}
