package dev.squadlobby.client.mixin;

import dev.squadlobby.client.compat.PlayerSkin;
import dev.squadlobby.client.skins.SkinLibrary;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Your own player in-game (first-person hand, third person, inventory) wears the skin you equipped in
 * the Locker, even before the account change reaches the server, and even if the server has no tab entry for you.
 */
@Mixin(AbstractClientPlayer.class)
public abstract class LocalPlayerSkinMixin {
	@Unique
	private PlayerSkin squadlobby$locker() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player == null || (Object) this != mc.player ? null : SkinLibrary.equippedInGame();
	}

	@Inject(method = "getSkinTextureLocation", at = @At("HEAD"), cancellable = true)
	private void squadlobby$lockerSkin(CallbackInfoReturnable<ResourceLocation> cir) {
		PlayerSkin locker = squadlobby$locker();
		if (locker != null) cir.setReturnValue(locker.texture());
	}

	@Inject(method = "getModelName", at = @At("HEAD"), cancellable = true)
	private void squadlobby$lockerModel(CallbackInfoReturnable<String> cir) {
		PlayerSkin locker = squadlobby$locker();
		if (locker != null) cir.setReturnValue(locker.modelName());
	}
}
