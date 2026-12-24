package dev.squadlobby.client.compat;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/** The few calls that differ between Minecraft versions (this copy: Minecraft 1.20.1). */
public final class Compat {
	private Compat() {}

	public static Screen optionsScreen(Screen parent) {
		return new OptionsScreen(parent, Minecraft.getInstance().options);
	}

	public static PlayerSkin skin(ResourceLocation texture, PlayerSkin.Model model) {
		return new PlayerSkin(texture, model);
	}

	/** The skin saved on someone's Minecraft account (the default one until it has loaded). */
	public static Supplier<PlayerSkin> accountSkin(GameProfile profile) {
		var id = profile.getId();
		var skin = new AtomicReference<>(new PlayerSkin(DefaultPlayerSkin.getDefaultSkin(id), PlayerSkin.model(DefaultPlayerSkin.getSkinModelName(id))));
		Minecraft.getInstance().getSkinManager().registerSkins(profile, (type, location, texture) -> {
			if (type == MinecraftProfileTexture.Type.SKIN) skin.set(new PlayerSkin(location, PlayerSkin.model(texture.getMetadata("model"))));
		}, false);
		return skin::get;
	}

	public static int clamp(long value, int min, int max) {
		return (int) Math.max(min, Math.min(max, value));
	}

	/** Leaves the world or server the same way as the pause menu's button. */
	public static void leaveWorld(Minecraft mc, Component reason) {
		boolean local = mc.isLocalServer();
		if (mc.level != null) mc.level.disconnect();
		if (local) mc.clearLevel(new GenericDirtMessageScreen(Component.translatable("menu.savingLevel")));
		else mc.clearLevel();
		mc.setScreen(new TitleScreen());
	}

	/** Draws a 3D character standing at the bottom of the box, like the vanilla skin preview does. */
	public static void character(GuiGraphics g, PlayerFigure model, ResourceLocation texture, float scale, float rotX, float rotY, float pivotY,
	                             int x0, int y0, int x1, int y1) {
		PoseStack pose = g.pose();
		pose.pushPose();
		pose.translate((x0 + x1) / 2f, y1, 100f);
		pose.scale(scale, scale, scale);
		pose.translate(0f, -0.0625f, 0f);
		pose.rotateAround(Axis.XP.rotationDegrees(rotX), 0f, pivotY, 0f);
		pose.mulPose(Axis.YP.rotationDegrees(rotY));
		g.flush();
		Lighting.setupForEntityInInventory();
		pose.scale(1f, 1f, -1f);
		pose.translate(0f, -1.501f, 0f);
		RenderType type = RenderType.entityTranslucent(texture);
		model.renderToBuffer(pose, g.bufferSource().getBuffer(type), 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
		g.flush();
		Lighting.setupFor3DItems();
		pose.popPose();
		// menus are drawn back to front: whatever comes next goes on top of the character
		RenderSystem.depthMask(true);
		RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
	}

	/** A picture at its own size. */
	public static void blit(GuiGraphics g, ResourceLocation texture, int x, int y, float u, float v, int w, int h, int texW, int texH) {
		blit(g, texture, x, y, u, v, w, h, w, h, texW, texH);
	}

	/** A part of a picture, stretched to w x h. */
	public static void blit(GuiGraphics g, ResourceLocation texture, int x, int y, float u, float v, int w, int h, int partW, int partH, int texW, int texH) {
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		g.blit(texture, x, y, w, h, u, v, partW, partH, texW, texH);
	}

	public static void wordWrap(GuiGraphics g, Font font, FormattedText text, int x, int y, int width, int color) {
		wordWrap(g, font, text, x, y, width, color, true);
	}

	public static void wordWrap(GuiGraphics g, Font font, FormattedText text, int x, int y, int width, int color, boolean shadow) {
		for (var line : font.split(text, width)) {
			g.drawString(font, line, x, y, color, shadow);
			y += 9;
		}
	}
}
