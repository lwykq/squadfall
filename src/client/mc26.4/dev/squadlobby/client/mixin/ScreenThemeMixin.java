package dev.squadlobby.client.mixin;

import dev.squadlobby.client.compat.DrawOnly;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Out-of-game menus get the Squadfall backdrop instead of the panorama + blur. In-game menus are untouched. */
@Mixin(Screen.class)
public abstract class ScreenThemeMixin implements DrawOnly {
	@Shadow public int width;
	@Shadow public int height;
	@Shadow @Final private List<Renderable> renderables;

	@Override
	public void squadlobbyDrawOnly(Renderable r) {
		renderables.add(r);
	}

	@Inject(method = "extractPanorama", at = @At("HEAD"), cancellable = true)
	private void squadlobby$themedBackdrop(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (Minecraft.getInstance().level != null) return;
		Theme.background(g, width, height, System.nanoTime() / 50_000_000f);
		ci.cancel();
	}

	@Inject(method = "extractBlurredBackground", at = @At("HEAD"), cancellable = true)
	private void squadlobby$noBlur(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (Minecraft.getInstance().level == null) ci.cancel();
	}
}
