package dev.squadlobby.client.mixin;

import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.pip.GuiSkinRenderer;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.pip.GuiSkinRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Minecraft draws every 3D player model on a menu through ONE shared picture, so when two characters of the same
 * size are on screen they both show whichever was drawn last (vanilla never shows two). The Squadfall lobby, the
 * loadouts and the shop show several, so every extra character gets its own renderer here.
 */
@Mixin(GuiRenderer.class)
public abstract class GuiRendererMixin {
	@Shadow @Final private GuiRenderState renderState;
	@Shadow @Final private FeatureRenderDispatcher featureRenderDispatcher;

	@Unique private final List<GuiSkinRenderer> squadlobby$skinPool = new ArrayList<>();
	@Unique private int squadlobby$skinIndex;

	@Inject(method = "preparePictureInPicture", at = @At("HEAD"))
	private void squadlobby$newFrame(CallbackInfo ci) {
		squadlobby$skinIndex = 0;
	}

	@Inject(method = "preparePictureInPictureState", at = @At("HEAD"), cancellable = true)
	private void squadlobby$ownPicturePerCharacter(PictureInPictureRenderState state, int guiScale, CallbackInfo ci) {
		if (!(state instanceof GuiSkinRenderState skin)) return;
		int i = squadlobby$skinIndex++;
		if (i == 0) return; // the first character uses Minecraft's own renderer
		while (squadlobby$skinPool.size() < i) squadlobby$skinPool.add(new GuiSkinRenderer());
		squadlobby$skinPool.get(i - 1).prepare(skin, renderState, featureRenderDispatcher, guiScale);
		ci.cancel();
	}

	@Inject(method = "close", at = @At("HEAD"))
	private void squadlobby$closePool(CallbackInfo ci) {
		for (GuiSkinRenderer r : squadlobby$skinPool) r.close();
		squadlobby$skinPool.clear();
	}
}
