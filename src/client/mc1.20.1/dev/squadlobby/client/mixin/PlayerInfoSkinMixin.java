package dev.squadlobby.client.mixin;

import com.mojang.authlib.GameProfile;
import dev.squadlobby.client.compat.PlayerSkin;
import dev.squadlobby.client.skins.SkinLibrary;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * You wear your Locker skin in-game straight away (third person, inventory, tab list), the same one
 * the lobby shows. The Locker also saves it to your Minecraft account, so other players see it too.
 */
@Mixin(PlayerInfo.class)
public abstract class PlayerInfoSkinMixin {
	@Shadow public abstract GameProfile getProfile();

	@Unique
	private PlayerSkin squadlobby$locker() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getUser() == null || !getProfile().getId().equals(mc.getUser().getProfileId())) return null;
		return SkinLibrary.equippedInGame();
	}

	@Inject(method = "getSkinLocation", at = @At("HEAD"), cancellable = true)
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
