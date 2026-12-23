package dev.squadlobby.client.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws Squadfall's in-game HUD (your squad, ready-up, the drop countdown) on top of the normal HUD. */
@Mixin(Hud.class)
public abstract class HudMixin {
	@Shadow public abstract boolean isHidden();

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void squadlobby$squadHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
		if (isHidden()) return;
		try {
			dev.squadlobby.client.ui.SquadHud.render(graphics);
		} catch (RuntimeException e) {
			dev.squadlobby.client.SquadLobbyClient.LOGGER.debug("squad hud failed", e);
		}
	}
}
