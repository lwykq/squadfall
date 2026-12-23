package dev.squadlobby.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/** Small UI sounds for lobby moments (countdown, drop-in, messages, level ups). */
public final class Sfx {
	private Sfx() {}

	private static void play(SoundEvent s, float pitch, float vol) {
		Minecraft mc = Minecraft.getInstance();
		mc.execute(() -> {
			try { mc.getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, vol)); } catch (RuntimeException ignored) {}
		});
	}

	/** One beep per countdown second, rising as it gets closer. */
	public static void countdown(int secondsLeft) { play(SoundEvents.NOTE_BLOCK_PLING.value(), secondsLeft <= 1 ? 1.6f : 1.0f + (3 - secondsLeft) * 0.2f, 0.6f); }
	public static void drop() { play(SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.9f, 0.8f); }
	public static void message() { play(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.4f, 0.5f); }
	public static void invite() { play(SoundEvents.NOTE_BLOCK_BELL.value(), 1.2f, 0.7f); }
	public static void ready() { play(SoundEvents.NOTE_BLOCK_PLING.value(), 1.8f, 0.4f); }
	public static void react() { play(SoundEvents.NOTE_BLOCK_XYLOPHONE.value(), 1.5f, 0.35f); }
	public static void levelUp() { play(SoundEvents.PLAYER_LEVELUP, 1.0f, 0.7f); }
	public static void challenge() { play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 0.6f); }
	/** The daily spin wheel ticking past a prize. */
	public static void tick(float pitch) { play(SoundEvents.NOTE_BLOCK_HAT.value(), pitch, 0.45f); }
	public static void win() { play(SoundEvents.NOTE_BLOCK_BELL.value(), 1.6f, 0.8f); play(SoundEvents.PLAYER_LEVELUP, 1.3f, 0.5f); }
}
