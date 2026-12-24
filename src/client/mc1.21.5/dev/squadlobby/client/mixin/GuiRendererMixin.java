package dev.squadlobby.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * In this version Screen.render paints the background right before the buttons. Squadfall's screens have already
 * painted theirs by then, and a second one would cover what they drew. (Newer versions need this class for the
 * lobby characters instead; here compat.Compat.character draws those.)
 */
@Mixin(Screen.class)
public abstract class GuiRendererMixin {
	@WrapOperation(method = "render", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/screens/Screen;renderBackground(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
	private void squadlobby$backgroundOnce(Screen self, GuiGraphics g, int mouseX, int mouseY, float partialTick, Operation<Void> original) {
		if (!self.getClass().getName().startsWith("dev.squadlobby.")) original.call(self, g, mouseX, mouseY, partialTick);
	}
}
