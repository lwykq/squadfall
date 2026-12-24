package dev.squadlobby.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.squadlobby.client.ui.ThemedWidgets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla buttons, sliders and text boxes drawn in the Squadfall style, but only in
 * out-of-game menus (no world loaded). In-game menus keep the normal Minecraft look.
 * (Only mixin classes may live in this package; helpers are in ui.ThemedWidgets.)
 */
public final class WidgetThemeMixins {
	private WidgetThemeMixins() {}

	@Mixin(AbstractButton.class)
	public abstract static class Button {
		@WrapOperation(method = "renderWidget", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphics;blitNineSliced(Lnet/minecraft/resources/ResourceLocation;IIIIIIIIII)V"))
		private void squadlobby$button(GuiGraphics g, ResourceLocation texture, int x, int y, int w, int h,
		                               int cornerW, int cornerH, int texW, int texH, int u, int v, Operation<Void> original) {
			if (!ThemedWidgets.themed()) { original.call(g, texture, x, y, w, h, cornerW, cornerH, texW, texH, u, v); return; }
			ThemedWidgets.button(g, (AbstractWidget) (Object) this, x, y, w, h, -1);
		}
	}

	@Mixin(AbstractSliderButton.class)
	public abstract static class Slider {
		@WrapOperation(method = "renderWidget", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphics;blitNineSliced(Lnet/minecraft/resources/ResourceLocation;IIIIIIIIII)V"))
		private void squadlobby$slider(GuiGraphics g, ResourceLocation texture, int x, int y, int w, int h,
		                               int cornerW, int cornerH, int texW, int texH, int u, int v, Operation<Void> original) {
			if (!ThemedWidgets.themed()) { original.call(g, texture, x, y, w, h, cornerW, cornerH, texW, texH, u, v); return; }
			if (w > 8) ThemedWidgets.sliderTrack(g, (AbstractWidget) (Object) this, x, y, w, h, -1);
			else ThemedWidgets.sliderHandle(g, x, y, w, h, -1);
		}
	}

	@Mixin(EditBox.class)
	public abstract static class TextBox {
		/** The frame (drawn first)... */
		@WrapOperation(method = "renderWidget", at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/client/gui/GuiGraphics;fill(IIIII)V"))
		private void squadlobby$editBox(GuiGraphics g, int x0, int y0, int x1, int y1, int color, Operation<Void> original) {
			if (!ThemedWidgets.themed()) { original.call(g, x0, y0, x1, y1, color); return; }
			ThemedWidgets.textBox(g, (AbstractWidget) (Object) this, x0, y0, x1 - x0, y1 - y0);
		}

		/** ...and the black inside, which the themed box already has. */
		@WrapOperation(method = "renderWidget", at = @At(value = "INVOKE", ordinal = 1, target = "Lnet/minecraft/client/gui/GuiGraphics;fill(IIIII)V"))
		private void squadlobby$editBoxInside(GuiGraphics g, int x0, int y0, int x1, int y1, int color, Operation<Void> original) {
			if (!ThemedWidgets.themed()) original.call(g, x0, y0, x1, y1, color);
		}
	}
}
