package dev.squadlobby.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;

/** Nothing to do in this version: it draws every character by itself (see compat.Compat.character). */
@Mixin(GuiGraphics.class)
public abstract class GuiRendererMixin {}
