package dev.squadlobby.client;

import dev.squadlobby.client.party.Admins;
import dev.squadlobby.client.party.PartyClient;
import dev.squadlobby.client.screen.LobbyScreen;
import dev.squadlobby.client.screen.LockerScreen;
import dev.squadlobby.client.screen.ModeSelectScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;

/**
 * Dev-only test scripts, never active for normal players:
 *   SQUADLOBBY_AUTOTOUR=1               visit each screen and screenshot it
 *   SQUADLOBBY_PARTYTEST=leader|member  two-client squad test (invite, ready, launch)
 */
final class DevTour {
	private DevTour() {}

	private static int ticks;
	private static int step;
	private static int phaseTicks;
	private static String role;

	static void install() {
		if (!net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()) return;
		if ("1".equals(System.getenv("SQUADLOBBY_AUTOTOUR"))) {
			TickHooks.register(DevTour::tour);
		}
		role = System.getenv("SQUADLOBBY_PARTYTEST");
		if (role != null) {
			TickHooks.register(DevTour::partyTest);
		}
	}

	// ---------------------------------------------------------------- screen tour

	private static void tour(Minecraft mc) {
		if (mc.gui.screen() == null && step == 0) return;
		ticks++;
		switch (step) {
			case 0 -> {
				if (ticks == 60) seedServers(mc);
				if (ticks == 61) mc.gui.setScreen(new LobbyScreen());
				if (ticks == 160) {
					shot(mc, "lobby");
					String start = System.getenv("SQUADLOBBY_TOURSTART"); // dev: jump to "step:tick"
					if (start != null && start.contains(":")) { step = Integer.parseInt(start.split(":")[0]); ticks = Integer.parseInt(start.split(":")[1]); }
					else { step = 50; ticks = 0; }
				}
			}
			case 50 -> { // emotes, then the classic menu and its way back
				if (ticks == 1 && mc.gui.screen() instanceof LobbyScreen l) { // chat: Enter opens, type, Enter sends
					l.keyPressed(new net.minecraft.client.input.KeyEvent(257, 0, 0));
					for (char ch : "hello lobby".toCharArray()) l.charTyped(new net.minecraft.client.input.CharacterEvent(ch));
					l.keyPressed(new net.minecraft.client.input.KeyEvent(257, 0, 0));
					boolean sent = false;
					for (var c : PartyClient.chatLines()) if (c.text().equals("hello lobby")) sent = true;
					log("lobby chat Enter sends: " + sent);
				}
				if (ticks == 5 && mc.gui.screen() instanceof LobbyScreen l) l.keyPressed(new net.minecraft.client.input.KeyEvent(66, 0, 0));
				if (ticks == 25) shot(mc, "emote-wheel");
				if (ticks == 30) { PartyClient.emote("shuffle"); mc.gui.screen().onClose(); log("after wheel -> " + mc.gui.screen().getClass().getSimpleName()); }
				if (ticks == 42) shot(mc, "emote-shuffle-1");
				if (ticks == 50) shot(mc, "emote-shuffle-2");
				if (ticks == 55) PartyClient.emote("cheer");
				if (ticks == 68) shot(mc, "emote-cheer");
				if (ticks == 70) PartyClient.emote("dab");
				if (ticks == 85) shot(mc, "emote-dab");
				if (ticks == 90) PartyClient.emote("");
				if (ticks == 100) press(mc, "Classic");
				if (ticks == 130) { shot(mc, "classic-menu"); log("classic -> " + mc.gui.screen().getClass().getSimpleName()); }
				if (ticks == 135) { mc.gui.setScreen(null); log("classic + setScreen(null) -> " + mc.gui.screen().getClass().getSimpleName()); }
				if (ticks == 140) press(mc, "BACK TO SQUADFALL");
				if (ticks == 150) { log("back -> " + mc.gui.screen().getClass().getSimpleName()); step = 60; ticks = 0; }
			}
			case 60 -> { // loading screens, friends, locker
				if (ticks == 5) mc.gui.setScreen(new dev.squadlobby.client.screen.LoadingScreenPicker(new LobbyScreen()));
				if (ticks == 30) shot(mc, "loading-picker");
				if (ticks == 35) { dev.squadlobby.client.theme.LoadingScreens.select("skydive"); mc.gui.setScreen(new net.minecraft.client.gui.screens.GenericMessageScreen(net.minecraft.network.chat.Component.literal("Saving world"))); }
				if (ticks == 55) shot(mc, "loading-skydive");
				if (ticks == 60) dev.squadlobby.client.theme.LoadingScreens.select("neon");
				if (ticks == 75) shot(mc, "loading-neon");
				if (ticks == 80) dev.squadlobby.client.theme.LoadingScreens.select("scene:HALLOWEEN");
				if (ticks == 95) shot(mc, "loading-halloween");
				if (ticks == 100) { dev.squadlobby.client.theme.LoadingScreens.select("theme"); mc.gui.setScreen(new dev.squadlobby.client.screen.InviteScreen(new LobbyScreen())); }
				if (ticks == 130) shot(mc, "friends");
				if (ticks == 135) mc.gui.setScreen(new LockerScreen(new LobbyScreen()));
				if (ticks == 160) shot(mc, "locker");
				if (ticks == 165) mc.gui.setScreen(new dev.squadlobby.client.screen.EmoteLockerScreen(new LobbyScreen()));
				if (ticks == 190) shot(mc, "emote-locker");
				if (ticks == 195) { dev.squadlobby.client.Progression.event("emote", 3); mc.gui.setScreen(new dev.squadlobby.client.screen.LevelScreen(new LobbyScreen())); }
				if (ticks == 220) { shot(mc, "level"); log("level " + dev.squadlobby.client.Progression.level() + ", xp " + dev.squadlobby.client.Progression.xp()); }
				if (ticks == 225) mc.gui.setScreen(new dev.squadlobby.client.screen.HelpScreen(new LobbyScreen()));
				if (ticks == 245) shot(mc, "help");
				if (ticks == 250) mc.gui.setScreen(new LobbyScreen());
				if (ticks == 270) PartyClient.react("GG");
				if (ticks == 274) shot(mc, "reaction");
				if (ticks == 280) press(mc, "PHOTO");
				if (ticks == 295) shot(mc, "photo-mode");
				if (ticks == 297) press(mc, "SCREENSHOT");
				if (ticks == 305) press(mc, "EXIT PHOTO");
				if (ticks == 310) log("after EXIT PHOTO, lobby buttons back: " + mc.gui.screen().children().size());
				if (ticks == 315) mc.gui.setScreen(new dev.squadlobby.client.screen.ProfileScreen(new LobbyScreen(), null));
				if (ticks == 340) shot(mc, "profile-mine");
				if (ticks == 341) press(mc, "ABOUT & PRIVACY");
				if (ticks == 342) press(mc, "Show my server");
				if (ticks == 345) log("share server after click: " + dev.squadlobby.client.party.Profile.showServer());
				if (ticks == 346) { press(mc, "Show my server"); press(mc, "LOOK"); }
				if (ticks == 350) mc.gui.setScreen(new dev.squadlobby.client.screen.ProfileScreen(new LobbyScreen(), "Notch"));
				if (ticks == 380) shot(mc, "profile-other");
				if (ticks == 385) mc.gui.setScreen(new dev.squadlobby.client.screen.SquadHubScreen(new LobbyScreen(), dev.squadlobby.client.screen.SquadHubScreen.Tab.SQUAD));
				if (ticks == 405) shot(mc, "squad-hub");
				if (ticks == 406) { step = 70; ticks = 0; }
			}
			case 70 -> { // shop, hats, profile tabs, alerts, admin, pop-ups
				if (ticks == 2) { log("coins " + Progression.coins() + ", level " + Progression.level()); mc.gui.setScreen(new dev.squadlobby.client.screen.ShopScreen(new LobbyScreen())); }
				if (ticks == 30) shot(mc, "shop-today");
				if (ticks == 32) { Progression.addCoins(1000); coinsBefore = Progression.coins(); press(mc, "ALL ITEMS"); }
				if (ticks == 36) press(mc, "COLOURS");
				if (ticks == 40) shot(mc, "shop-all");
				if (ticks == 42) { // click the first colour we don't own yet (tiles = the unlabelled buttons, in shop order)
					java.util.List<Shop.Item> shown = new java.util.ArrayList<>();
					for (Shop.Item i : Shop.all()) if (i.kind() == Progression.Kind.PAD || i.kind() == Progression.Kind.TAG) shown.add(i);
					int n = 0;
					for (var child : mc.gui.screen().children()) if (child instanceof net.minecraft.client.gui.components.AbstractButton b && b.getMessage().getString().isEmpty()
						&& !(child instanceof dev.squadlobby.client.ui.LobbyAvatar)) {
						if (n < shown.size() && !shown.get(n).owned() && buyItem == null) { buyItem = shown.get(n); b.onPress(new net.minecraft.client.input.KeyEvent(257, 0, 0)); log("clicked shop tile " + buyItem.name()); break; }
						n++;
					}
				}
				if (ticks == 50) { shot(mc, "shop-selected"); press(mc, "BUY"); }
				if (ticks == 56) { shot(mc, "shop-confirm"); press(mc, "YES, BUY"); }
				if (ticks == 62) {
					log("bought " + (buyItem == null ? "-" : buyItem.name()) + ": owned=" + (buyItem != null && buyItem.owned()) + ", coins " + coinsBefore + " -> " + Progression.coins());
					shot(mc, "shop-bought");
					press(mc, "EQUIP");
				}
				if (ticks == 70) { log("after EQUIP: title=" + Progression.titleId() + " pad=" + Progression.padId() + " tag=" + Progression.tagId()); mc.gui.setScreen(new dev.squadlobby.client.screen.GearScreen(new LobbyScreen())); }
				if (ticks == 90) { shot(mc, "gear"); LobbyConfig.set("gearHat", "cap"); LobbyConfig.set("gearBack", "backpack"); dev.squadlobby.client.skins.SkinLibrary.gearChanged(); mc.gui.setScreen(new dev.squadlobby.client.screen.GearScreen(new LobbyScreen())); }
				if (ticks == 110) shot(mc, "gear-wearing");
				if (ticks == 112) mc.gui.setScreen(new LobbyScreen());
				if (ticks == 135) { shot(mc, "lobby-with-gear"); log("squad skin includes gear: " + (dev.squadlobby.client.skins.SkinLibrary.currentForSquad() != null)); }
				if (ticks == 137) { LobbyConfig.set("gearHat", null); LobbyConfig.set("gearBack", null); dev.squadlobby.client.skins.SkinLibrary.gearChanged(); }
				if (ticks == 140) {
					LobbyConfig.set("profileFrame", "gold"); LobbyConfig.set("profileEffect", "sparkle"); LobbyConfig.set("profileEmote", "wave"); LobbyConfig.set("profileBanner", "galaxy");
					mc.gui.setScreen(new dev.squadlobby.client.screen.ProfileScreen(new LobbyScreen(), null));
				}
				if (ticks == 165) shot(mc, "profile-look");
				if (ticks == 167) press(mc, "ABOUT & PRIVACY");
				if (ticks == 180) { shot(mc, "profile-about"); press(mc, "LOOK"); }
				if (ticks == 185) {
					dev.squadlobby.client.ui.Notify.push(dev.squadlobby.client.ui.Notify.Kind.MESSAGE, "Tester2", "want to play?", null, "Tester2", "");
					dev.squadlobby.client.ui.Notify.push(dev.squadlobby.client.ui.Notify.Kind.INVITE, "Tester2 invited you to their squad", "JOIN from the Squadfall menu", null, "Tester2", "ABCDEF|");
					mc.gui.setScreen(new LobbyScreen());
				}
				if (ticks == 200) shot(mc, "lobby-toasts");
				if (ticks == 202) mc.gui.setScreen(new dev.squadlobby.client.screen.SquadHubScreen(new LobbyScreen(), dev.squadlobby.client.screen.SquadHubScreen.Tab.ALERTS));
				if (ticks == 220) { shot(mc, "hub-alerts"); log("alerts: " + dev.squadlobby.client.ui.Notify.all().size() + ", unread after viewing: " + dev.squadlobby.client.ui.Notify.unread()); press(mc, "PLAY"); }
				if (ticks == 235) { shot(mc, "hub-play"); press(mc, "SETTINGS"); }
				if (ticks == 250) { shot(mc, "hub-settings"); press(mc, "Alerts:"); }
				if (ticks == 255) { log("alert style after click: " + dev.squadlobby.client.ui.Notify.style()); press(mc, "Alerts:"); press(mc, "Alerts:"); }
				if (ticks == 258) log("alert style back to: " + dev.squadlobby.client.ui.Notify.style());
				if (ticks == 260) {
					log("admin: " + Admin.isMe());
					if (Admin.isMe()) mc.gui.setScreen(new dev.squadlobby.client.screen.AdminScreen(new LobbyScreen()));
				}
				if (ticks == 280 && Admin.isMe()) { shot(mc, "admin"); int c = Progression.coins(); press(mc, "+1,000 COINS"); log("admin +1,000 coins: " + c + " -> " + Progression.coins()); }
				if (ticks == 284 && Admin.isMe()) { int l = Progression.level(); press(mc, "+1 LEVEL"); log("admin +1 level: " + l + " -> " + Progression.level()); }
				if (ticks == 288 && Admin.isMe()) { press(mc, "UNLOCK ALL"); log("admin unlock all: " + Admin.unlockAll() + ", shop outfit unlocked: " + Progression.has(Progression.Kind.OUTFIT, "tux", Progression.SHOP)); press(mc, "UNLOCK ALL"); }
				if (ticks == 292 && Admin.isMe()) { press(mc, "TEST POP-UPS"); }
				if (ticks == 296 && Admin.isMe()) shot(mc, "admin-popups");
				if (ticks == 300) { coinsBefore = Progression.coins(); mc.gui.setScreen(new dev.squadlobby.client.screen.SpinScreen(new LobbyScreen())); }
				if (ticks == 315) { shot(mc, "spin-ready"); press(mc, "SPIN!"); }
				if (ticks == 345) shot(mc, "spin-spinning");
				if (ticks == 470) { shot(mc, "spin-result"); log("spin: coins " + coinsBefore + " -> " + Progression.coins() + ", spins " + Progression.stat("spins") + ", ready again: " + Progression.spinReady()); }
				if (ticks == 475) { mc.gui.setScreen(new dev.squadlobby.client.screen.LoadoutScreen(new LobbyScreen())); }
				if (ticks == 480) { press(mc, "SAVE"); LobbyConfig.set("gearHat", "headband"); LobbyConfig.set("equippedSkin", "outfit:neon"); dev.squadlobby.client.skins.SkinLibrary.gearChanged(); }
				if (ticks == 485) { // save the second slot (second SAVE button)
					int n = 0;
					for (var child : mc.gui.screen().children()) if (child instanceof net.minecraft.client.gui.components.AbstractButton b && b.getMessage().getString().equals("SAVE") && n++ == 1) { b.onPress(new net.minecraft.client.input.KeyEvent(257, 0, 0)); break; }
				}
				if (ticks == 504) for (int i = 0; i < 2; i++) { // what each loadout preview really shows (body front pixel)
					var l = dev.squadlobby.client.skins.Loadouts.get(i);
					var p = l == null ? null : dev.squadlobby.client.skins.SkinLibrary.preview("loadout" + i, l.skin(), l.hat(), l.back());
					String px = "-";
					if (p != null && mc.getTextureManager().getTexture(p.body().texturePath()) instanceof net.minecraft.client.renderer.texture.DynamicTexture d && d.getPixels() != null)
						px = Integer.toHexString(d.getPixels().getPixel(22, 24));
					log("loadout " + i + ": skin='" + (l == null ? "-" : l.skin()) + "' hat='" + (l == null ? "-" : l.hat()) + "' preview=" + (p == null ? "null" : p.body().texturePath()) + " bodyPixel=" + px);
				}
				if (ticks == 505) { shot(mc, "loadouts"); }
				if (ticks == 512 && System.getenv("SQUADLOBBY_TOURSTOP") != null) mc.stop();
				if (ticks == 507) { dev.squadlobby.client.skins.Loadouts.wear(0); log("wore loadout 1: skin=" + LobbyConfig.get("equippedSkin", "mine") + " hat=" + dev.squadlobby.client.skins.Gear.hatId() + ", wearing slot 1: " + dev.squadlobby.client.skins.Loadouts.wearing(0)); }
				if (ticks == 510) { mc.gui.setScreen(new dev.squadlobby.client.screen.LevelScreen(new LobbyScreen())); }
				if (ticks == 515) press(mc, "GOALS");
				if (ticks == 530) { shot(mc, "pass-goals"); press(mc, "RANKS"); }
				if (ticks == 545) { shot(mc, "pass-ranks"); press(mc, "DAILY"); }
				if (ticks == 550) mc.gui.setScreen(new LobbyScreen());
				if (ticks == 570) Progression.addXp(Progression.XP_PER_LEVEL);
				if (ticks == 578) shot(mc, "lobby-level-up");
				if (ticks == 600) { mc.gui.setScreen(new LobbyScreen()); step = 69; ticks = 0; }
			}
			case 69 -> {
				if (ticks == 1) mc.gui.setScreen(new ModeSelectScreen(new LobbyScreen(), true));
				if (ticks == 30) shot(mc, "modes-worlds");
				if (ticks == 35) mc.gui.setScreen(new dev.squadlobby.client.screen.ConversationScreen(new LobbyScreen(), "Notch"));
				if (ticks == 55) shot(mc, "conversation-empty");
				if (ticks == 60) { mc.gui.setScreen(new LobbyScreen()); step = 1; ticks = 0; }
			}
			case 1 -> { if (ticks == 10) mc.gui.setScreen(new ModeSelectScreen(mc.gui.screen())); if (ticks == 80) next(mc, "modes"); }
			case 2 -> { if (ticks == 10) mc.gui.setScreen(new LockerScreen(new LobbyScreen())); if (ticks == 60) next(mc, "locker"); }
			case 3 -> { // "back to main menu" paths must land on the lobby, never vanilla
				if (ticks == 10) mc.gui.setScreen(new net.minecraft.client.gui.screens.worldselection.SelectWorldScreen(new LobbyScreen()));
				if (ticks == 20) { mc.gui.setScreen(null); log("setScreen(null) -> " + mc.gui.screen().getClass().getSimpleName()); }
				if (ticks == 30) { mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen()); log("setScreen(TitleScreen) -> " + mc.gui.screen().getClass().getSimpleName()); }
				if (ticks == 40) { step = 30; ticks = 0; }
			}
			case 30 -> { // vanilla menus in the Squadfall theme
				if (ticks == 5) mc.gui.setScreen(dev.squadlobby.client.compat.Compat.optionsScreen(new LobbyScreen()));
				if (ticks == 40) shot(mc, "options");
				if (ticks == 45) mc.gui.setScreen(new net.minecraft.client.gui.screens.options.VideoSettingsScreen(new LobbyScreen(), mc, mc.options));
				if (ticks == 80) shot(mc, "video-settings");
				if (ticks == 85) mc.gui.setScreen(new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(new LobbyScreen()));
				if (ticks == 120) shot(mc, "multiplayer");
				if (ticks == 125) mc.gui.setScreen(new LobbyScreen());
				if (ticks == 130) { step = 40; ticks = 0; }
			}
			case 40 -> { // holiday themes + music
				String[] themes = {"AUTO", "HALLOWEEN", "SPACE", "NEON", "OCEAN", "VOLCANO", "FOREST", "SQUADFALL", "CHRISTMAS"};
				if (ticks == 1) { savedXp = LobbyConfig.get("xp", "0"); LobbyConfig.set("xp", "60000"); } // unlock the pass themes for the test
				if (ticks == 2) { // every song must parse
					for (var t : dev.squadlobby.client.theme.HolidayTheme.values()) {
						try {
							var s = dev.squadlobby.client.theme.Songs.forTheme(t);
							StringBuilder lens = new StringBuilder();
							for (var tr : s.tracks()) lens.append(tr.steps().size()).append(' ');
							log("song ok " + t + " '" + s.title() + "' steps=" + lens.toString().trim());
						} catch (Exception e) { log("song BROKEN " + t + ": " + e.getMessage()); }
					}
				}
				int idx = ticks / 50;
				if (ticks % 50 == 1 && idx < themes.length) {
					dev.squadlobby.client.theme.ThemeManager.choose(themes[idx]);
					mc.gui.setScreen(idx == 0 ? new dev.squadlobby.client.screen.ThemeScreen(new LobbyScreen()) : new LobbyScreen());
				}
				if (ticks % 50 == 45 && idx < themes.length) {
					log("theme " + themes[idx] + " -> " + dev.squadlobby.client.theme.ThemeManager.current() + ", music: " + dev.squadlobby.client.theme.MenuMusic.nowPlaying());
					shot(mc, "theme-" + themes[idx]);
				}
				if (ticks == themes.length * 50 + 2) { mc.gui.setScreen(new dev.squadlobby.client.screen.LevelScreen(new LobbyScreen())); }
				if (ticks == themes.length * 50 + 4) shot(mc, "pass-max");
				if (ticks == themes.length * 50 + 5) {
					step = 41; ticks = 0;
				}
			}
			case 41 -> { // pass outfits on your character (set directly: no account upload in tests)
				String[] outfits = {"hoodie", "neon", "astro", "lava", "galaxy", "gold"};
				int idx = ticks / 30;
				if (ticks % 30 == 1 && idx < outfits.length) {
					if (idx == 0) dev.squadlobby.client.skins.SkinLibrary.reload();
					LobbyConfig.set("equippedSkin", "outfit:" + outfits[idx]);
					LobbyConfig.set("equippedModel", "wide");
					mc.gui.setScreen(idx == 0 ? new LockerScreen(new LobbyScreen()) : new LobbyScreen());
				}
				if (ticks % 30 == 25 && idx < outfits.length) shot(mc, "outfit-" + outfits[idx]);
				if (ticks == outfits.length * 30 + 2) {
					LobbyConfig.set("equippedSkin", null);
					LobbyConfig.set("equippedModel", null);
					LobbyConfig.set("xp", savedXp);
					dev.squadlobby.client.theme.ThemeManager.choose("AUTO");
					mc.gui.setScreen(new LobbyScreen());
					step = 4; ticks = 0;
				}
			}
			case 4 -> { // Esc out of Create World
				if (ticks == 5) net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.openFresh(mc, () -> mc.gui.setScreen(null));
				if (ticks == 50) shot(mc, "create-world");
				if (ticks == 60) { mc.gui.screen().onClose(); }
				if (ticks == 70) { log("Esc on Create World -> " + mc.gui.screen().getClass().getSimpleName()); step = 5; ticks = 0; }
			}
			case 5 -> { // create a real world, pause, Save & Quit
				if (ticks == 5) net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.openFresh(mc, () -> mc.gui.setScreen(null));
				if (ticks >= 60 && ticks % 40 == 0 && mc.level == null && worldTicks == 0) {
					if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.worldselection.CreateWorldScreen) press(mc, "Create New World");
					else if (mc.gui.screen() instanceof LobbyScreen) net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.openFresh(mc, () -> mc.gui.setScreen(null));
				}
				if (ticks > 60 && mc.level != null && worldTicks < 1000) {
					worldTicks++;
					if (worldTicks == 100) {
						shot(mc, "in-world");
						if (!(mc.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen)) mc.pauseGame(false);
					}
					if (worldTicks == 125) shot(mc, "in-game-pause");
					if (worldTicks == 127) press(mc, "SQUADFALL");
					if (worldTicks == 140) { shot(mc, "in-game-hub"); log("pause SQUADFALL -> " + mc.gui.screen().getClass().getSimpleName()); }
					if (worldTicks == 142) press(mc, "PLAY");
					if (worldTicks == 150) { shot(mc, "in-game-play"); press(mc, "ALERTS"); }
					if (worldTicks == 158) { shot(mc, "in-game-alerts"); press(mc, "SETTINGS"); }
					if (worldTicks == 166) { shot(mc, "in-game-settings"); press(mc, "FRIENDS"); }
					if (worldTicks == 180) { shot(mc, "in-game-friends"); mc.gui.screen().onClose(); }
					if (worldTicks == 185) press(mc, "BACK TO GAME");
					if (worldTicks == 190) {
						log("back to game -> " + (mc.gui.screen() == null ? "game" : mc.gui.screen().getClass().getSimpleName()));
						dev.squadlobby.client.ui.Notify.push(dev.squadlobby.client.ui.Notify.Kind.MESSAGE, "Tester2", "you there?", null, "Tester2", "");
						Progression.playMinute(false); // (one minute toward the playtime reward)
					}
					if (worldTicks == 205) shot(mc, "in-game-hud-toast");
					if (worldTicks == 210) mc.pauseGame(false);
					if (worldTicks == 220) {
						worldTicks = 1000;
						press(mc, "Quit");
					}
				}
				if (worldTicks >= 1000 && mc.level == null && mc.gui.screen() != null
					&& !(mc.gui.screen() instanceof net.minecraft.client.gui.screens.GenericMessageScreen)) {
					if (worldTicks++ == 1040) {
						log("Save & Quit -> " + mc.gui.screen().getClass().getSimpleName());
						shot(mc, "after-quit");
					}
					if (worldTicks == 1060) { step = 6; ticks = 0; worldTicks = 0; }
				}
				if (ticks > 20 * 120) { log("TIMEOUT in world test"); mc.stop(); }
			}
			case 6 -> { // ready up for a world: pick it as the mode, READY, and it opens
				if (ticks == 5) dev.squadlobby.client.modes.ServerModes.refreshWorlds();
				if (ticks == 40) {
					var ws = dev.squadlobby.client.modes.ServerModes.worlds();
					log("worlds found: " + ws.size());
					if (!ws.isEmpty()) dev.squadlobby.client.modes.ServerModes.selectWorld(ws.getFirst());
					mc.gui.setScreen(new LobbyScreen());
				}
				if (ticks == 60) shot(mc, "lobby-world-mode");
				if (ticks == 62) press(mc, "READY");
				if (ticks > 62 && mc.level != null && worldTicks == 0) { worldTicks = 1; log("READY opened the world: " + mc.isLocalServer()); }
				if (worldTicks > 0 && worldTicks < 1000 && mc.level != null && mc.player != null && ++worldTicks == 80) {
					shot(mc, "world-from-ready");
					mc.pauseGame(false);
				}
				if (worldTicks == 80 && mc.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen) { worldTicks = 1000; press(mc, "Quit"); }
				if (worldTicks >= 1000 && mc.level == null && mc.gui.screen() instanceof LobbyScreen) { log("back in lobby after world"); step = 99; mc.stop(); }
				if (ticks > 20 * 120) { log("TIMEOUT in world-ready test"); mc.stop(); }
			}
			default -> {}
		}
	}

	private static String savedXp = "0";
	private static int coinsBefore;
	private static Shop.Item buyItem;
	private static int rejoinAt, droppedAt, dropStopAt;
	private static boolean sawModeAlert, pressedReady, sawGift, loggedReady, sawAdmin;
	private static int worldTicks;
	private static int inWorldTicks, gameTicks, blockedBefore, invitedAt, blockAt;
	private static boolean sawGameDm, sawGameInvite;
	private static final long testStart = System.currentTimeMillis();

	private static int countText(String text) {
		int n = 0;
		for (var m : dev.squadlobby.client.party.Dms.conversation("Tester1")) if (m.text.equals(text)) n++;
		return n;
	}
	private static boolean together;
	private static boolean sawWorld, sawSkin, sawEmote, sawChat, sawAllLead, sawPromote, sawDm, sawReact;

	/** The kick button must get the click, not the 3D character behind it. */
	private static boolean kickClickable(Minecraft mc) {
		var screen = mc.gui.screen();
		for (var child : screen.children()) {
			if (child instanceof net.minecraft.client.gui.components.AbstractButton b && "x".equals(b.getMessage().getString())) {
				double x = b.getX() + b.getWidth() / 2.0, y = b.getY() + b.getHeight() / 2.0;
				for (var c : screen.children()) if (c.isMouseOver(x, y)) return c == b; // first child under the mouse wins the click
			}
		}
		return false;
	}

	private static void press(Minecraft mc, String label) {
		for (var child : mc.gui.screen().children()) {
			if (child instanceof net.minecraft.client.gui.components.AbstractButton b && b.getMessage().getString().contains(label)) {
				log("pressing '" + b.getMessage().getString() + "'");
				b.onPress(new net.minecraft.client.input.KeyEvent(257, 0, 0));
				return;
			}
		}
		log("no button containing '" + label + "' on " + mc.gui.screen().getClass().getSimpleName());
	}

	private static void next(Minecraft mc, String name) {
		shot(mc, name);
		step++;
		ticks = 0;
	}

	// ---------------------------------------------------------------- squad test

	private static void partyTest(Minecraft mc) {
		if (mc.gui.screen() == null && step == 0) return;
		ticks++;
		phaseTicks++;
		PartyClient.State s = PartyClient.state();
		boolean leader = "leader".equals(role);

		if (ticks > 20 * 480) { log("TIMEOUT at step " + step); mc.stop(); return; }
		if (!leader && !sawGift && Progression.owns(Progression.Kind.TITLE, "spender")) { sawGift = true; log("GIFT received: Big Spender title"); }

		switch (step) {
			case 0 -> { // get to the lobby
				if (ticks == 60) {
					seedServers(mc);
					LobbyConfig.set("selectedServer", "localhost");
					LobbyConfig.set("selectedServerName", "My Test Server");
					mc.gui.setScreen(new LobbyScreen());
					advance();
				}
			}
			case 1 -> { // leader picks Trio + shares code; member joins with the code
				if (PartyClient.status() != PartyClient.Status.ONLINE) return;
				java.nio.file.Path codeFile = java.nio.file.Path.of(System.getenv().getOrDefault("SQUADLOBBY_CODEFILE", "squadcode.txt"));
				if (leader) {
					if (phaseTicks == 10) PartyClient.setPublic(true); // friends can join without the code
					if (phaseTicks == 20) PartyClient.setSize(3);
					if (s.party() != null && s.party().maxSize() == 3 && !s.party().code().isEmpty() && phaseTicks % 20 == 0) {
						try { java.nio.file.Files.writeString(codeFile, s.party().code()); } catch (Exception ignored) {}
					}
					if (s.inSquad()) { log("squad formed with " + s.others().getFirst().name() + ", size " + s.party().maxSize()); advance(); }
				} else {
					PartyClient.watch("Tester1");
					var lc = PartyClient.cardOf("Tester1");
					if (lc.canJoinSquad() && !s.inSquad() && phaseTicks % 40 == 20) { log("Tester1's squad is PUBLIC: joining without a code (" + lc.squadOpen() + " open)"); PartyClient.joinCode(lc.squad()); }
					if (phaseTicks > 600 && phaseTicks % 40 == 0 && !s.inSquad()) {
						try {
							String code = java.nio.file.Files.readString(codeFile).trim();
							log("joining with code " + code);
							PartyClient.joinCode(code);
						} catch (Exception ignored) {}
					}
					if (s.inSquad()) { log("joined squad"); advance(); }
				}
			}
			case 2 -> { // member changes skin + readies up; leader must see both
				if (!leader && phaseTicks == 18) PartyClient.chat("hi from the squad chat");
				if (leader && phaseTicks == 50 && Admin.isMe()) { PartyClient.announce("hello squad from the admin"); log("admin announcement sent"); }
				if (!leader && !sawAdmin) for (var a : dev.squadlobby.client.ui.Notify.all()) if (a.kind() == dev.squadlobby.client.ui.Notify.Kind.ADMIN) { sawAdmin = true; log("ADMIN announcement pop-up: '" + a.text() + "', leader shows as admin: " + (!s.others().isEmpty() && PartyClient.extraOf(s.others().getFirst().uuid()).admin())); }
				if (!leader && phaseTicks == 20) PartyClient.react("LET'S GO!");
				if (leader && !sawReact && !s.others().isEmpty() && PartyClient.reactionOf(s.others().getFirst().uuid()) != null) { sawReact = true; log("sees reaction: " + PartyClient.reactionOf(s.others().getFirst().uuid()).text() + ", squadmate level " + PartyClient.extraOf(s.others().getFirst().uuid()).level()); }
				if (!leader && phaseTicks == 22) log("command handled: " + dev.squadlobby.client.party.InGame.handleCommand("sfmsg Tester1 private hello"));
				if (leader && !sawDm) for (var c : PartyClient.chatLines()) if (c.text().equals("private hello")) { sawDm = true; log("private message received: " + c.name()); }
				if (leader && phaseTicks == 30 && mc.gui.screen() instanceof LobbyScreen) log("kick button clickable: " + kickClickable(mc));
				if (leader && !sawChat) for (var c : PartyClient.chatLines()) if (c.text().equals("hi from the squad chat")) { sawChat = true; log("chat received from " + c.name()); }
				if (leader && phaseTicks == 45) PartyClient.setAllLead(true);
				if (!leader && !sawAllLead && s.party() != null && s.party().allLead()) { sawAllLead = true; log("sees everyone-leads ON"); }
				if (leader && phaseTicks == 55 && !s.others().isEmpty()) PartyClient.promote(s.others().getFirst().uuid());
				if (!leader && !sawPromote && s.isLeader() && s.inSquad()) { sawPromote = true; log("I am the squad leader now"); }
				if (leader && phaseTicks == 75) { log("leader after promote: " + (s.isLeader() ? "me" : "squadmate")); shot(mc, "after-promote"); }
				if (leader && phaseTicks == 76) mc.gui.setScreen(new dev.squadlobby.client.screen.ConversationScreen(mc.gui.screen(), "Tester2"));
				if (leader && phaseTicks == 86) {
					shot(mc, "conversation");
					log("unread after opening chat: " + PartyClient.unread("Tester2") + ", copies of the private message: " + dev.squadlobby.client.party.Dms.conversation("Tester2").size());
					var card = PartyClient.cardOf("Tester2");
					log("friend card: online=" + card.online() + " where=" + card.where() + " level=" + card.level() + " title=" + card.title());
					mc.gui.screen().onClose();
				}
				if (leader && phaseTicks == 15) PartyClient.setSize(1);
				if (leader && phaseTicks == 25) log("size after asking for SOLO with 2 people: " + s.party().maxSize());
				if (leader && phaseTicks == 26) PartyClient.setSize(5);
				if (leader && phaseTicks == 40) log("size after asking for 5: " + s.party().maxSize());
				if (!leader && phaseTicks == 12) PartyClient.emote("shuffle");
				if (leader && !sawEmote && !s.others().isEmpty() && "shuffle".equals(s.others().getFirst().emote())) {
					sawEmote = true;
					log("sees squadmate doing emote " + s.others().getFirst().emote());
					shot(mc, "leader-sees-emote");
				}
				if (!leader && phaseTicks == 10) {
					try {
						var alex = dev.squadlobby.client.skins.SkinLibrary.byKey("builtin:alex");
						PartyClient.shareSkin(alex.pngBytes(net.minecraft.world.entity.player.PlayerModelType.SLIM), true);
						log("changed skin to Alex");
					} catch (Exception e) { log("skin change failed " + e); }
				}
				if (leader && !s.others().isEmpty() && PartyClient.skinOf(s.others().getFirst().uuid()) != null && !sawSkin) { sawSkin = true; log("sees squadmate's new skin"); }
				if (leader && phaseTicks == 30) mc.gui.setScreen(new dev.squadlobby.client.screen.InviteScreen(mc.gui.screen()));
				if (leader && phaseTicks == 70) { shot(mc, "leader-invite-screen"); mc.gui.screen().onClose(); }
				if (leader && phaseTicks < 90) return;
				if (!leader && phaseTicks == 40) PartyClient.setReady(true);
				if (leader && s.othersReady() && phaseTicks > 60) { shot(mc, "leader-squad-ready"); advance(); }
				if (!leader && s.meReady() && phaseTicks > 60) { shot(mc, "member-ready"); advance(); }
			}
			case 3 -> { // leader presses READY -> countdown -> launch; member should follow
				if (leader && phaseTicks == 40 && mc.gui.screen() instanceof LobbyScreen lobby) { lobby.pressReady(); log("leader pressed READY"); }
				if (leader && phaseTicks == 60) shot(mc, "leader-countdown");
				if (!(mc.gui.screen() instanceof LobbyScreen) && phaseTicks > 5) {
					log((leader ? "leader" : "member") + " left lobby -> " + mc.gui.screen().getClass().getSimpleName());
					advance();
				}
			}
			case 4 -> {
				if (leader && phaseTicks == 10) PartyClient.sendGift("Tester2", "TITLE", "spender", ok -> log("gift sent: " + ok));
				if (!leader && phaseTicks == 5) {
					var conv = dev.squadlobby.client.party.Dms.conversation("Tester1");
					int st = conv.isEmpty() ? -1 : conv.getLast().status;
					log("my private message status: " + (st == 2 ? "SEEN" : st == 1 ? "DELIVERED" : st == 0 ? "SENT" : "none"));
				}
				if (phaseTicks == 20) shot(mc, (leader ? "leader" : "member") + "-launched");
				if (phaseTicks == 50) log("still in squad after leaving the game: " + PartyClient.state().inSquad());
				if (phaseTicks == 60) { log("PASS"); advance(); }
			}
			case 5 -> { // ready up for a world: the leader hosts it, the squadmate joins over the network
				if (!leader && phaseTicks == 5 && s.isLeader() && !s.others().isEmpty()) PartyClient.promote(s.others().getFirst().uuid());
				if (leader && phaseTicks == 10) dev.squadlobby.client.modes.ServerModes.refreshWorlds();
				if (leader && phaseTicks == 60) {
					var ws = dev.squadlobby.client.modes.ServerModes.worlds();
					log("I lead: " + s.isLeader() + ", worlds: " + ws.size());
					if (!ws.isEmpty()) dev.squadlobby.client.modes.ServerModes.selectWorld(ws.getFirst());
				}
				if (phaseTicks == 90) { log("squad mode: " + (s.party() == null ? "-" : s.party().modeIp())); PartyClient.setReady(true); }
				// test accounts are offline accounts: let them in without a Microsoft login check (real accounts pass it)
				if (leader && mc.getSingleplayerServer() != null) mc.getSingleplayerServer().setUsesAuthentication(false);
				if (!leader && phaseTicks % 200 == 0 && mc.gui.screen() != null) log("member screen: " + mc.gui.screen().getClass().getSimpleName() + " " + mc.gui.screen().getTitle().getString());
				if (mc.level != null && !sawWorld && mc.player != null && ++inWorldTicks > 80) {
					sawWorld = true;
					log((leader ? "hosting the world, open to squad at " + PartyClient.currentServer() : "joined the leader's world at " + PartyClient.currentServer()));
					shot(mc, (leader ? "leader" : "member") + "-in-world");
				}
				if (sawWorld && phaseTicks % 20 == 0 && mc.level != null && mc.player != null && !together) {
					log("players in world: " + mc.level.players().size());
					if (mc.level.players().size() >= 2) { together = true; log("WORLD PASS: both players in the same world"); }
					else if (phaseTicks > 1600) { log("WORLD FAIL"); mc.stop(); }
				}
				// the squad drop from inside the game: everyone leaves the world for the picked mode
				if (pressedReady && mc.level == null && PartyClient.lastDropAt() > 0 && droppedAt != -2) {
					droppedAt = -2;
					log("SQUAD DROP FROM IN GAME: left the world for the squad's mode -> " + (mc.gui.screen() == null ? "-" : mc.gui.screen().getClass().getSimpleName()));
					log("IN-GAME PASS");
					dropStopAt = ticks + 100;
				}
				if (dropStopAt > 0 && ticks == dropStopAt) { shot(mc, (leader ? "leader" : "member") + "-after-drop"); advance(); }
				// both playing: private messages, invites and blocking while in a game
				if (together && mc.level != null) {
					gameTicks++;
					if (leader) {
						if (gameTicks == 40) PartyClient.dm("Tester2", "in game hello");
						if (invitedAt == 0 && gameTicks > 100 && !s.inSquad()) { invitedAt = gameTicks; PartyClient.invite("Tester2"); log("Tester2 left my squad; invited them while they play"); }
						if (invitedAt > 0 && gameTicks == invitedAt + 300) PartyClient.dm("Tester2", "blocked hello");
						if (invitedAt > 0 && gameTicks > invitedAt + 500 && !s.invites().isEmpty() && rejoinAt == 0) {
							PartyClient.decline(s.invites().getFirst().partyId()); // (they invite me back too: I stay the leader)
						}
						if (invitedAt > 0 && gameTicks > invitedAt + 300 && s.inSquad() && rejoinAt == 0) {
							rejoinAt = gameTicks;
							log("Tester2 is back in my squad (we're both still playing)");
						}
						if (rejoinAt > 0 && gameTicks == rejoinAt + 60) {
							LobbyConfig.set("selectedServer", "localhost"); // pick the next mode from inside the game
							LobbyConfig.set("selectedServerName", "My Test Server");
							log("picked the next mode while playing");
						}
						if (rejoinAt > 0 && !pressedReady && s.othersReady() && s.inSquad() && gameTicks > rejoinAt + 60) {
							pressedReady = true;
							mc.gui.setScreen(new dev.squadlobby.client.screen.SquadHubScreen(null, dev.squadlobby.client.screen.SquadHubScreen.Tab.PLAY));
						}
						if (pressedReady && droppedAt == 0 && mc.gui.screen() instanceof dev.squadlobby.client.screen.SquadHubScreen && !s.meReady()) {
							shot(mc, "leader-in-game-play");
							press(mc, "READY UP");
							log("leader pressed READY UP in game: everyone ready = " + PartyClient.state().allReady());
							droppedAt = -1;
						}
						if (gameTicks == 2400) { log("IN-GAME TIMEOUT"); mc.stop(); }
					} else {
						if (!sawGameDm) for (var m : dev.squadlobby.client.party.Dms.conversation("Tester1")) if (m.text.equals("in game hello") && m.time > testStart) {
							sawGameDm = true;
							boolean alert = false;
							for (var a : dev.squadlobby.client.ui.Notify.all()) if (a.kind() == dev.squadlobby.client.ui.Notify.Kind.MESSAGE && a.text().equals("in game hello")) alert = true;
							log("in game: private message arrived, pop-up alert: " + alert);
							shot(mc, "member-in-game-dm-toast");
						}
						if (gameTicks == 150) { PartyClient.leave(); log("left the squad (so an invite can arrive)"); }
						if (!sawGameInvite && gameTicks > 150 && !PartyClient.state().invites().isEmpty()) {
							sawGameInvite = true;
							blockAt = gameTicks + 20;
							boolean alert = false;
							for (var a : dev.squadlobby.client.ui.Notify.all()) if (a.kind() == dev.squadlobby.client.ui.Notify.Kind.INVITE) alert = true;
							log("in game: invite arrived, pop-up alert: " + alert);
						}
						if (blockAt > 0 && gameTicks == blockAt) { blockedBefore = countText("blocked hello"); dev.squadlobby.client.party.Social.setBlocked("Tester1", true); log("blocked Tester1"); }
						if (blockAt > 0 && gameTicks == blockAt + 450) {
							log("blocked player's message got through: " + (countText("blocked hello") > blockedBefore));
							dev.squadlobby.client.party.Social.setBlocked("Tester1", false);

						}
						if (blockAt > 0 && gameTicks > blockAt + 450 && rejoinAt == 0 && !PartyClient.state().invites().isEmpty()) {
							rejoinAt = gameTicks;
							PartyClient.accept(PartyClient.state().invites().getFirst().partyId());
							log("accepted the invite while playing");
						}
						// ready up from inside the game once the leader picks the next mode
						if (!sawModeAlert) for (var a : dev.squadlobby.client.ui.Notify.all()) if (a.kind() == dev.squadlobby.client.ui.Notify.Kind.READY && a.title().contains("My Test Server")) {
							sawModeAlert = true;
							log("in game: pop-up '" + a.title() + "'");
							mc.pauseGame(false); // the pause menu has a READY UP button
						}
						if (sawModeAlert && !pressedReady && mc.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen && phaseTicks % 10 == 0) {
							pressedReady = true;
							shot(mc, "member-pause-ready");
							press(mc, "READY UP");
						}
						if (pressedReady && !loggedReady && PartyClient.state().meReady()) { loggedReady = true; log("pressed READY UP in the pause menu: ready=true"); }
						if (gameTicks == 2400) { dev.squadlobby.client.party.Social.setBlocked("Tester1", false); log("IN-GAME TIMEOUT"); mc.stop(); }
					}
				}
			}
			case 6 -> adminTest(mc, leader, s);
			default -> {}
		}
	}

	private static boolean kickSent, inOwnWorld, kickedLogged, sawMax, sawAdminMsg, sawAdminRole, sawBan, sawUnban, sawRevoke;
	private static int kickAt, ownWorldTicks, revealAt;

	/** The owner's admin tools on another player: kick from game, max level, gift (+ gift screen), message, admin, ban. */
	private static void adminTest(Minecraft mc, boolean leader, PartyClient.State s) {
		if (leader) {
			if (!Admins.isOwner()) { if (phaseTicks == 5) { log("ADMIN TEST SKIPPED: no owner key here"); mc.stop(); } return; }
			if (phaseTicks % 20 == 0) PartyClient.watch("Tester2");
			if (!kickSent && PartyClient.cardOf("Tester2").inGame()) { if (kickAt == 0) kickAt = phaseTicks + 60; }
			if (!kickSent && kickAt > 0 && phaseTicks >= kickAt) { kickSent = true; kickAt = phaseTicks; Admins.command("Tester2", "kick", null, r -> log("kick: " + r)); }
			if (kickSent) {
				int t = phaseTicks - kickAt;
				if (t == 200) { com.google.gson.JsonObject g = new com.google.gson.JsonObject(); g.addProperty("kind", "OUTFIT"); g.addProperty("id", "tux"); Admins.command("Tester2", "gift", g, r -> log("admin gift: " + r)); }
				if (t == 210) Admins.command("Tester2", "maxlevel", null, r -> log("max level: " + r));
				if (t == 220) { com.google.gson.JsonObject m = new com.google.gson.JsonObject(); m.addProperty("text", "hello from the owner"); Admins.command("Tester2", "msg", m, r -> log("admin msg: " + r)); }
				if (t == 260) Admins.command("Tester2", "adminoffer", null, r -> log("admin offer: " + r));
				if (t == 520) Admins.setBanned("Tester2", true, r -> log("ban: " + r));
				if (t == 680) Admins.setBanned("Tester2", false, r -> log("unban: " + r));
				if (t == 840) Admins.removeAdmin("Tester2", r -> log("remove admin: " + r));
				if (t == 1000) { log("admins now: " + Admins.adminList().size() + ", bans: " + Admins.banList().size()); log("ADMIN TEST DONE"); mc.stop(); }
			}
			if (phaseTicks == 3000) { log("ADMIN TEST TIMEOUT (leader)"); mc.stop(); }
			return;
		}
		// member: play in my own world until the admin kicks me
		if (phaseTicks == 20) net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.openFresh(mc, () -> mc.gui.setScreen(null));
		if (!inOwnWorld && phaseTicks >= 60 && phaseTicks % 40 == 0 && mc.level == null && mc.gui.screen() instanceof net.minecraft.client.gui.screens.worldselection.CreateWorldScreen) press(mc, "Create New World");
		if (!inOwnWorld && mc.level != null && mc.player != null && ++ownWorldTicks == 60) { inOwnWorld = true; log("in my own world, playing"); }
		if (inOwnWorld && !kickedLogged && mc.level == null) {
			kickedLogged = true;
			log("KICKED by the admin: taken out of my world -> " + (mc.gui.screen() == null ? "-" : mc.gui.screen().getClass().getSimpleName()));
			revealAt = phaseTicks + 60;
		}
		if (revealAt > 0 && phaseTicks == revealAt && !(mc.gui.screen() instanceof LobbyScreen) && !(mc.gui.screen() instanceof dev.squadlobby.client.screen.GiftRevealScreen)) mc.gui.setScreen(new LobbyScreen());
		if (mc.gui.screen() instanceof dev.squadlobby.client.screen.GiftRevealScreen && phaseTicks % 30 == 0) {
			boolean opened = false;
			for (var c : mc.gui.screen().children()) if (c instanceof net.minecraft.client.gui.components.AbstractButton b && b.getMessage().getString().equals("OPEN")) opened = true;
			if (opened) { shot(mc, "member-gift-wrapped"); press(mc, "OPEN"); }
			else {
				var p = dev.squadlobby.client.party.Gifts.pending();
				log("GIFT SCREEN: revealed " + (p.isEmpty() ? "?" : p.getFirst().itemName() + " from " + p.getFirst().from() + (p.getFirst().admin() ? " (admin)" : "")));
				shot(mc, "member-gift-revealed");
				press(mc, p.size() > 1 ? "NEXT GIFT" : "DONE");
			}
		}
		if (!sawMax && Progression.level() >= Progression.MAX_LEVEL) { sawMax = true; log("admin gave me MAX LEVEL: level " + Progression.level()); }
		if (!sawAdminMsg) for (var a : dev.squadlobby.client.ui.Notify.all()) if (a.kind() == dev.squadlobby.client.ui.Notify.Kind.ADMIN && a.text().equals("hello from the owner")) { sawAdminMsg = true; log("admin message pop-up: " + a.title()); }
		if (!sawAdminRole && Admins.listed(mc.getUser().getProfileId())) { sawAdminRole = true; log("I'm an ADMIN now: can command = " + Admins.canCommand() + ", owner tools = " + Admins.isOwner()); }
		if (!sawBan && PartyClient.status() == PartyClient.Status.BANNED) { sawBan = true; log("BANNED: squads are off (status " + PartyClient.status() + ", in squad " + PartyClient.state().inSquad() + ")"); }
		if (sawBan && !sawUnban && PartyClient.status() == PartyClient.Status.ONLINE) { sawUnban = true; log("UNBANNED: squads back on"); }
		if (sawAdminRole && !sawRevoke && !Admins.listed(mc.getUser().getProfileId())) { sawRevoke = true; log("admin role removed"); log("ADMIN TEST DONE"); mc.stop(); }
		if (phaseTicks == 3000) { log("ADMIN TEST TIMEOUT (member)"); mc.stop(); }
	}

	private static void advance() {
		step++;
		phaseTicks = 0;
	}

	// ---------------------------------------------------------------- helpers

	private static void shot(Minecraft mc, String name) {
		Screenshot.grab(mc, false);
		log("screenshot: " + name);
	}

	private static void log(String s) {
		SquadLobbyClient.LOGGER.info("DevTour[{}] {}", role == null ? "tour" : role, s);
	}

	private static void seedServers(Minecraft mc) {
		ServerList list = new ServerList(mc);
		list.load();
		if (list.size() > 0) return;
		list.add(new ServerData("Hypixel", "mc.hypixel.net", ServerData.Type.OTHER), false);
		list.add(new ServerData("CubeCraft", "play.cubecraft.net", ServerData.Type.OTHER), false);
		list.add(new ServerData("Wynncraft", "play.wynncraft.com", ServerData.Type.OTHER), false);
		list.add(new ServerData("My Test Server", "localhost", ServerData.Type.OTHER), false);
		list.save();
	}
}
