package dev.squadlobby.client;

import net.minecraft.client.Minecraft;

import java.util.Locale;
import java.util.UUID;

/**
 * Squadfall admin: the player friedalez (the mod's owner). Admins get the ADMIN panel (give XP, levels and
 * coins, unlock everything, refresh the shop, test notifications, announce to the squad) and an ADMIN badge
 * that friends and squadmates see.
 *
 * Only a signed-in Microsoft account counts: those have random (version 4) ids, while offline/cracked
 * accounts get name-based (version 3) ids, so someone can't become admin just by using the name.
 */
public final class Admin {
	private Admin() {}

	public static final String ADMIN_NAME = "friedalez";

	/** Is this you: the owner, or an admin the owner added? */
	public static boolean isMe() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.getUser() == null) return false;
		return isAdmin(mc.getUser().getName(), mc.getUser().getProfileId());
	}

	/** Signed in as the owner (friedalez)? */
	public static boolean isOwnerAccount() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.getUser() == null) return false;
		return isOwner(mc.getUser().getName(), mc.getUser().getProfileId());
	}

	/** Is this player (name + account id) an admin (the owner or one they added)? Used for badges too. */
	public static boolean isAdmin(String name, UUID id) {
		return isOwner(name, id) || dev.squadlobby.client.party.Admins.listed(id);
	}

	private static boolean isOwner(String name, UUID id) {
		if (name == null) return false;
		if (name.toLowerCase(Locale.ROOT).equals(ADMIN_NAME) && id != null && id.version() == 4) return true;
		// test builds only: SQUADLOBBY_ADMIN_TEST=<test account name> lets a developer try the admin tools offline
		String test = System.getenv("SQUADLOBBY_ADMIN_TEST");
		return test != null && !test.isBlank() && name.equalsIgnoreCase(test.strip())
			&& net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment();
	}

	/** Admin switch: everything counts as unlocked (without changing your level). */
	public static boolean unlockAll() {
		return isMe() && "1".equals(LobbyConfig.get("adminUnlockAll", "0"));
	}

	public static void setUnlockAll(boolean on) {
		if (isMe()) LobbyConfig.set("adminUnlockAll", on ? "1" : "0");
	}

	/** Show the ADMIN badge on your profile and name tag (on by default). */
	public static boolean showBadge() {
		return !"0".equals(LobbyConfig.get("adminBadge", "1"));
	}

	public static void setShowBadge(boolean on) {
		if (isMe()) LobbyConfig.set("adminBadge", on ? "1" : "0");
	}

	/** Should others see you as admin right now? */
	public static boolean broadcast() {
		return isMe() && showBadge();
	}
}
