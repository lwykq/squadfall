package dev.squadlobby.client.mixin;

import dev.squadlobby.client.skins.SkinLibrary;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Your own player in-game (first-person hand, third person, inventory) wears the skin you equipped in
 * the Locker, even before the account change reaches the server, and even if the server has no tab entry for you.
 */
@Mixin(AbstractClientPlayer.class)
public abstract class LocalPlayerSkinMixin {
	@Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
	private void squadlobby$lockerSkin(CallbackInfoReturnable<PlayerSkin> cir) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || (Object) this != mc.player) return;
		PlayerSkin locker = SkinLibrary.equippedInGame();
		if (locker != null) cir.setReturnValue(locker);
	}
}
