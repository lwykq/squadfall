package dev.squadlobby.client.compat;

/** A pressed key. Newer Minecraft versions have this class themselves. */
public record KeyEvent(int key, int scancode, int modifiers) {}
