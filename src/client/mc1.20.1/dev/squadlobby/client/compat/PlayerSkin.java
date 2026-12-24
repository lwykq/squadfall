package dev.squadlobby.client.compat;

import net.minecraft.resources.ResourceLocation;

/** A skin and its arm size. Newer Minecraft versions have this class themselves. */
public record PlayerSkin(ResourceLocation texture, Model model) {
	public enum Model { SLIM, WIDE }

	public static Model model(String name) { return "slim".equals(name) ? Model.SLIM : Model.WIDE; }
	public String modelName() { return model == Model.SLIM ? "slim" : "default"; }
}
