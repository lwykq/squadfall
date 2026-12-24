package dev.squadlobby.client.compat;

import net.minecraft.client.gui.components.Renderable;

/** Every Screen has this (see ScreenThemeMixin): draw something without it taking clicks. */
public interface DrawOnly {
	void squadlobbyDrawOnly(Renderable r);
}
