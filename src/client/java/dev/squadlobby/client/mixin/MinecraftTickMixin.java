package dev.squadlobby.client.mixin;

import dev.squadlobby.client.TickHooks;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Runs Squadfall's tick hooks at the end of every client tick (replaces Fabric API's tick event). */
@Mixin(Minecraft.class)
public abstract class MinecraftTickMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void squadlobby$afterTick(CallbackInfo ci) {
		TickHooks.run((Minecraft) (Object) this);
	}
}
