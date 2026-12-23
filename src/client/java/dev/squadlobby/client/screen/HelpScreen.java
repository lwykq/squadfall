package dev.squadlobby.client.screen;

import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Every Squadfall control, on 3 tabs: the lobby, while you play, and levels / shop / cosmetics. */
public class HelpScreen extends Screen {
	private static int tab;
	private final Screen parent;
	private int tickCount;

	private static final String[] TABS = {"LOBBY", "IN GAME", "LEVELS & SHOP"};

	private static final String[][][] ROWS = {
		{
			{"READY", "Everyone ready = the squad drops in together (servers or worlds)"},
			{"MODES", "Pick a server or one of your singleplayer worlds (tabs at the top right)"},
			{"EMOTE", "Emote wheel. Do the same dance as a squadmate and you move in sync"},
			{"☺  /  PHOTO", "Quick reactions over your head  /  hide the menus for a squad picture"},
			{"Chat", "Chat with your squad, then SEND  •  @name message = private"},
			{"♛ / x above a mate", "Make them leader / remove them (leader only)"},
			{"FRIENDS", "Status, MSG, INVITE, JOIN their game, click a name for their profile"},
			{"✉ (top right)", "Your alerts: messages, invites, rewards, squad news"},
			{"Profile", "Your card: title, banner, frame, effect, showcase emote, privacy"},
			{"LOCKER", "Skins and outfits, HATS & BACK, EMOTES, LOADOUTS, loading screens"},
		},
		{
			{"Esc > SQUADFALL", "Your squad, PLAY (ready up from in game), ALERTS, SETTINGS"},
			{"Esc > READY UP", "Ready for the squad's next game in one click"},
			{"Pop-ups", "Top-right corner. Each one is saved in ALERTS with a button"},
			{"Squad HUD", "Top-left: your level, your squad, who's ready, next reward"},
			{"PLAY > PICK MODE", "Leader picks the next game from inside a game"},
			{"PLAY > RECENT", "Play one of your recent games again"},
			{"SETTINGS", "Pop-ups or chat, do not disturb, HUD, messages in game"},
			{"/sf", "Typed commands still work too"},
			{"Privacy", "Chat and status use a public relay: don't share anything personal"},
		},
		{
			{"Level bar", "Top-left of the lobby: your level, XP and coins (click for the PASS)"},
			{"XP", "15 min played = +150 XP (+50% with a squadmate), first game a day,"},
			{"", "login streak, daily + weekly challenges, lifetime GOALS"},
			{"PASS", "Every level unlocks something and gives coins. RANKS = friends this week"},
			{"★ SPIN", "A free daily spin: coins, XP, a mystery item or the jackpot"},
			{"SHOP", "Spend coins. New featured items and daily deals (25% off) every day"},
			{"♡ WISHLIST", "Get a pop-up when a wishlisted item is in the daily deals"},
			{"GIFT", "Buy something for a friend (they get it even if they're offline)"},
			{"LOADOUTS", "Save 3 whole looks and switch with one click"},
		},
	};

	public HelpScreen(Screen parent) {
		super(Component.literal("Controls"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int x = 16 + (int) (font.width("HOW IT WORKS") * 2f) + 12;
		for (int i = 0; i < TABS.length; i++) {
			int t = i, w = font.width(TABS[i]) + 10;
			addRenderableWidget(new LobbyButton(x, 12, w, 14, Component.literal(TABS[i]), LobbyButton.Style.TAB, b -> { tab = t; rebuildWidgets(); }).selected(tab == i));
			x += w + 2;
		}
		addRenderableWidget(new LobbyButton(16, height - 26, 70, 18, Component.literal("< BACK"), LobbyButton.Style.PANEL, b -> onClose()));
	}

	@Override
	public void tick() {
		tickCount++;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		if (minecraft.level != null) g.fill(0, 0, width, height, 0xB0000000);
		else Theme.background(g, width, height, tickCount + partialTick);
		Theme.panel(g, 16, 32, width - 32, height - 32 - 34, false);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		Theme.bigText(g, font, "HOW IT WORKS", 16, 10, 2f, Theme.TEXT);
		String[][] rows = ROWS[tab];
		int y = 42, keyW = 0;
		for (String[] r : rows) keyW = Math.max(keyW, font.width(r[0]) + 10);
		for (String[] r : rows) {
			if (y + 11 > height - 36) break;
			if (!r[0].isEmpty()) {
				Theme.round(g, 26, y - 1, keyW, 11, 3, 0x50FFFFFF, 0x30FFFFFF);
				g.text(font, r[0], 31, y + 1, Theme.TEXT, false);
			}
			g.text(font, Theme.trim(font, r[1], width - 60 - keyW), 30 + keyW + 4, y + 1, Theme.TEXT_DIM, false);
			y += 15;
		}
	}
}
