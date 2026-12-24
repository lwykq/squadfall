package dev.squadlobby.client.compat;

/** A mouse click. Newer Minecraft versions have this class themselves. */
public record MouseButtonEvent(double x, double y, int button) {}
