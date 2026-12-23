package dev.squadlobby.client.skins;

import dev.squadlobby.client.LobbyConfig;
import dev.squadlobby.client.Progression;

/**
 * Loadouts: save your whole look (skin or outfit, hat, back item, glow pad, name colour and emote wheel) in one of
 * 3 slots and switch between them with one click.
 */
public final class Loadouts {
	private Loadouts() {}

	public static final int SLOTS = 3;

	/** One saved look. skin "" = your own Minecraft skin. */
	public record Loadout(String skin, String model, String hat, String back, String pad, String tag, String wheel) {
		String encode() { return String.join("|", skin, model, hat, back, pad, tag, wheel); }

		static Loadout decode(String s) {
			if (s == null || s.isBlank()) return null;
			String[] f = s.split("\\|", -1);
			if (f.length < 7) return null;
			return new Loadout(f[0], f[1], f[2], f[3], f[4], f[5], f[6]);
		}

		public String skinName() {
			if (skin.isEmpty()) return "My skin";
			SkinLibrary.Entry e = SkinLibrary.byKey(skin);
			return e == null ? "?" : e.name;
		}
	}

	public static Loadout get(int slot) { return Loadout.decode(LobbyConfig.get("loadout." + slot, null)); }

	public static String name(int slot) { return LobbyConfig.get("loadoutName." + slot, "Loadout " + (slot + 1)); }

	/** What you're wearing right now. */
	public static Loadout current() {
		return new Loadout(LobbyConfig.get("equippedSkin", ""), LobbyConfig.get("equippedModel", "wide"), Gear.hatId(), Gear.backId(),
			Progression.padId(), Progression.tagId(), LobbyConfig.get("emoteWheel", ""));
	}

	public static void save(int slot) {
		LobbyConfig.set("loadout." + slot, current().encode());
	}

	/** Puts the loadout on. Returns false if the slot is empty. */
	public static boolean wear(int slot) {
		Loadout l = get(slot);
		if (l == null) return false;
		LobbyConfig.set("equippedSkin", l.skin.isEmpty() ? null : l.skin);
		LobbyConfig.set("equippedModel", l.skin.isEmpty() ? null : l.model);
		LobbyConfig.set("gearHat", l.hat.isEmpty() ? null : l.hat);
		LobbyConfig.set("gearBack", l.back.isEmpty() ? null : l.back);
		LobbyConfig.set("padStyle", l.pad);
		LobbyConfig.set("tagStyle", l.tag);
		if (!l.wheel.isEmpty()) LobbyConfig.set("emoteWheel", l.wheel);
		SkinLibrary.gearChanged();
		var share = SkinLibrary.currentForSquad();
		if (share != null) {
			dev.squadlobby.client.party.PartyClient.shareSkin(share.png(), share.slim());
			if (!l.skin.isEmpty() || !l.hat.isEmpty() || !l.back.isEmpty()) SkinUploader.upload(share.png(), share.slim()); // so everyone in game sees it too
		}
		dev.squadlobby.client.party.PartyClient.profileChanged();
		return true;
	}

	/** Is this what you're wearing right now? */
	public static boolean wearing(int slot) {
		Loadout l = get(slot);
		return l != null && l.encode().equals(current().encode());
	}
}
