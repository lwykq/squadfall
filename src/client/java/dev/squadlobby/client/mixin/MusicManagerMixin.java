package dev.squadlobby.client.mixin;

import dev.squadlobby.client.theme.MenuMusic;
import net.minecraft.client.sounds.MusicManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps Minecraft's own menu music quiet while Squadfall's theme music (or silence) is chosen. In-game music is untouched. */
@Mixin(MusicManager.class)
public abstract class MusicManagerMixin {
	@Shadow public abstract void stopPlaying();

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void squadlobby$themeMusic(CallbackInfo ci) {
		if (MenuMusic.replacesVanillaMusic()) {
			stopPlaying();
			ci.cancel();
		}
	}
}
