package dev.squadlobby.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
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
			target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/ResourceLocation;IIIII)V"))
		private void squadlobby$button(GuiGraphics g, RenderPipeline pipeline, ResourceLocation sprite, int x, int y, int w, int h, int color,
		                               Operation<Void> original) {
			if (!ThemedWidgets.themed()) { original.call(g, pipeline, sprite, x, y, w, h, color); return; }
			ThemedWidgets.button(g, (AbstractWidget) (Object) this, x, y, w, h, color);
		}
	}

	@Mixin(AbstractSliderButton.class)
	public abstract static class Slider {
		@WrapOperation(method = "renderWidget", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/ResourceLocation;IIIII)V"))
		private void squadlobby$slider(GuiGraphics g, RenderPipeline pipeline, ResourceLocation sprite, int x, int y, int w, int h, int color,
		                               Operation<Void> original) {
			if (!ThemedWidgets.themed()) { original.call(g, pipeline, sprite, x, y, w, h, color); return; }
			if (w > 8) ThemedWidgets.sliderTrack(g, (AbstractWidget) (Object) this, x, y, w, h, color);
			else ThemedWidgets.sliderHandle(g, x, y, w, h, color);
		}
	}

	@Mixin(EditBox.class)
	public abstract static class TextBox {
		@WrapOperation(method = "renderWidget", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/ResourceLocation;IIII)V"))
		private void squadlobby$editBox(GuiGraphics g, RenderPipeline pipeline, ResourceLocation sprite, int x, int y, int w, int h,
		                                Operation<Void> original) {
			if (!ThemedWidgets.themed()) { original.call(g, pipeline, sprite, x, y, w, h); return; }
			ThemedWidgets.textBox(g, (AbstractWidget) (Object) this, x, y, w, h);
		}
	}
}
