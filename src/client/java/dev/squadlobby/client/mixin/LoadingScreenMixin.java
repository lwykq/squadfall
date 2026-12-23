package dev.squadlobby.client.mixin;

import dev.squadlobby.client.theme.LoadingScreens;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Your chosen Squadfall loading screen behind "Connecting...", "Loading terrain" and "Saving world". */
public final class LoadingScreenMixin {
	private LoadingScreenMixin() {}

	/** Connecting to a server / joining a world (these use Screen's own background). */
	@Mixin(Screen.class)
	public abstract static class Base {
		@Shadow public int width;
		@Shadow public int height;

		@Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
		private void squadlobby$loadingScreen(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
			Object self = this;
			if (self instanceof ConnectScreen || self instanceof ProgressScreen) {
				LoadingScreens.drawFull(g, self, width, height);
				ci.cancel();
			}
		}
	}

	/** "Loading terrain" (not nether/end portal travel, which keeps its portal look). */
	@Mixin(LevelLoadingScreen.class)
	public abstract static class Level extends Screen {
		@Shadow private LevelLoadingScreen.Reason reason;

		private Level() { super(null); }

		@Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
		private void squadlobby$loadingScreen(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
			if (reason != LevelLoadingScreen.Reason.OTHER) return;
			LoadingScreens.drawFull(g, this, width, height);
			ci.cancel();
		}
	}

	/** "Saving world", "Joining world" and other short messages between screens. */
	@Mixin(GenericMessageScreen.class)
	public abstract static class Message extends Screen {
		private Message() { super(null); }

		@Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
		private void squadlobby$loadingScreen(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
			LoadingScreens.drawFull(g, this, width, height);
			ci.cancel();
		}
	}
}
