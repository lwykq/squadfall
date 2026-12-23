package dev.squadlobby.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.squadlobby.client.ui.ThemedWidgets;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.resources.Identifier;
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
		@WrapOperation(method = "extractDefaultSprite", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V"))
		private void squadlobby$button(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h, int color,
		                               Operation<Void> original) {
			if (!ThemedWidgets.themed()) { original.call(g, pipeline, sprite, x, y, w, h, color); return; }
			ThemedWidgets.button(g, (AbstractWidget) (Object) this, x, y, w, h, color);
		}
	}

	@Mixin(AbstractSliderButton.class)
	public abstract static class Slider {
		@WrapOperation(method = "extractWidgetRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V"))
		private void squadlobby$slider(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h, int color,
		                               Operation<Void> original) {
			if (!ThemedWidgets.themed()) { original.call(g, pipeline, sprite, x, y, w, h, color); return; }
			if (w > 8) ThemedWidgets.sliderTrack(g, (AbstractWidget) (Object) this, x, y, w, h, color);
			else ThemedWidgets.sliderHandle(g, x, y, w, h, color);
		}
	}

	@Mixin(EditBox.class)
	public abstract static class TextBox {
		@WrapOperation(method = "extractWidgetRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
		private void squadlobby$editBox(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h,
		                                Operation<Void> original) {
			if (!ThemedWidgets.themed()) { original.call(g, pipeline, sprite, x, y, w, h); return; }
			ThemedWidgets.textBox(g, (AbstractWidget) (Object) this, x, y, w, h);
		}
	}
}
