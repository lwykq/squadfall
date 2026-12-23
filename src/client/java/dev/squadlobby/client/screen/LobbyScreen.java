package dev.squadlobby.client.screen;

import com.mojang.authlib.GameProfile;
import dev.squadlobby.client.SquadLobbyClient;
import dev.squadlobby.client.modes.ServerModes;
import dev.squadlobby.client.party.PartyClient;
import dev.squadlobby.client.skins.SkinFetcher;
import dev.squadlobby.client.skins.SkinLibrary;
import dev.squadlobby.client.ui.Emotes;
import dev.squadlobby.client.ui.LobbyAvatar;
import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The main lobby: you in the middle, your squad standing beside you (full size, 3D, their real skins),
 * squad chat bottom-left, the mode card and READY bottom-right.
 */
public class LobbyScreen extends Screen {
	private static final int BAR_H = 26;
	private static final int KEY_H = 72, KEY_B = 66, KEY_ENTER = 257, KEY_NUMPAD_ENTER = 335, KEY_T = 84, KEY_ESCAPE = 256;
	private static final int READY_COUNTDOWN_TICKS = 60; // 3 seconds
	private static final int MAX_SLOTS = 7;
	private static final int CARD_W = 124, SIDE_W = 124;

	private static final String[] NEWS = {
		"NEW: the ITEM SHOP! Spend the coins you earn from levels on outfits, hats, emotes and more.",
		"NEW: a free DAILY SPIN every day - coins, XP or a mystery item.",
		"NEW: ready up from inside your game: Esc > SQUADFALL > PLAY.",
		"NEW: hats and back items in LOCKER > HATS & BACK. They go on any skin.",
		"Every 15 minutes you play gives XP - more with a squadmate!",
		"Gift shop items to friends, even when they're offline.",
		"Save your favourite looks in LOCKER > LOADOUTS.",
		"Pick a mode in the bottom right, then hit READY.",
		"Check RANKS in the PASS: who got the most XP this week?",
	};

	/** Characters are kept between re-layouts (no model rebuild = no stutter when the squad changes). */
	private static final Map<UUID, LobbyAvatar> AVATARS = new HashMap<>();
	private static final Map<UUID, Supplier<PlayerSkin>> ACCOUNT_SKINS = new HashMap<>();
	private static String chatDraft = "";

	/** Top of the bar / bottom of the screen we lay out in. Other clients (Lunar) draw overlays at the edges, so we keep clear. */
	private int barY, TOP_BAR = BAR_H, bottom;
	private LobbyButton readyButton;
	private LobbyButton modeCard;
	private EditBox chatBox;
	private static boolean reactionsOpen, photoMode;
	private static final String[] REACTIONS = {"GG", "LET'S GO!", "READY?", "WAIT!", "<3", "LOL", "NICE"};
	private long lastInput = System.currentTimeMillis();
	private int lastBeep = -1;
	private int friendsTabX, friendsTabW;
	private LobbyButton sendButton, closeChatButton;
	private static boolean chatOpen;
	private int readyTicks = -1;
	private int tickCount;
	private String squadSignature = "";
	private boolean modelsMissing;
	private int sizeLabelX;
	private int[] playerRect = {0, 0, 0, 0};

	/** Where each squad slot is (x, y, w, h of the character), filled in init(). */
	private final List<int[]> slotRects = new ArrayList<>();
	private final List<PartyClient.Member> slotMembers = new ArrayList<>();

	public LobbyScreen() {
		super(Component.literal("Squadfall"));
	}

	@Override
	protected void init() {
		int[] insets = dev.squadlobby.client.MainMenuDetector.overlayInsets();
		barY = insets[0];
		TOP_BAR = barY + BAR_H;
		bottom = height - insets[1];
		ServerModes.refresh(false);
		if (SkinLibrary.all().isEmpty()) SkinLibrary.reload();
		dev.squadlobby.client.Progression.dailyLogin(); // once a day: login streak reward
		dev.squadlobby.client.Progression.checkGoals();
		dev.squadlobby.client.Progression.checkWishlist();
		PartyClient.State party = PartyClient.state();
		if (photoMode) { initPhotoMode(party); return; }
		squadSignature = signature(party);
		modelsMissing = false;

		// ---- top bar ----
		int x = 90;
		x += tab(x, "PLAY", true, b -> {});
		x += tab(x, "LOCKER", false, b -> minecraft.gui.setScreen(new LockerScreen(this)));
		x += tab(x, "MODES", false, b -> openModes()); // servers and worlds (tabs inside)
		friendsTabX = x;
		friendsTabW = tab(x, "FRIENDS", false, b -> minecraft.gui.setScreen(new InviteScreen(this)));
		x += friendsTabW;
		x += tab(x, "PASS", false, b -> minecraft.gui.setScreen(new LevelScreen(this)));
		int tabsEnd = x + tab(x, "SHOP", false, b -> minecraft.gui.setScreen(new ShopScreen(this)));

		int right = width - 4;
		addRenderableWidget(new LobbyButton(right - 34, barY + 4, 34, 18, Component.literal("QUIT"), LobbyButton.Style.DANGER, b -> minecraft.stop()));
		addRenderableWidget(new LobbyButton(right - 86, barY + 4, 48, 18, Component.literal("OPTIONS"), LobbyButton.Style.PANEL,
			b -> minecraft.gui.setScreen(dev.squadlobby.client.compat.Compat.optionsScreen(this))));
		boolean muted = dev.squadlobby.client.theme.MenuMusic.mode() == dev.squadlobby.client.theme.MenuMusic.Mode.OFF;
		LobbyButton mute = new LobbyButton(right - 106, barY + 4, 18, 18, Component.literal(muted ? "x" : "♪"),
			muted ? LobbyButton.Style.DANGER : LobbyButton.Style.PANEL, b -> {
				dev.squadlobby.client.theme.MenuMusic.setMode(muted ? dev.squadlobby.client.theme.MenuMusic.Mode.THEME : dev.squadlobby.client.theme.MenuMusic.Mode.OFF);
				rebuildWidgets();
			});
		mute.setTooltip(Tooltip.create(Component.literal(muted ? "Unmute music" : "Mute music")));
		if (tabsEnd + 2 <= right - 106) addRenderableWidget(mute); // narrow screens: it's in Theme & Music

		// ---- bottom-left links ----
		addRenderableWidget(new LobbyButton(4, bottom - 15, 34, 13, Component.literal("Classic"), LobbyButton.Style.TAB, b -> {
			SquadLobbyClient.classicMenu = true; // stays until "BACK TO SQUADFALL" is pressed
			minecraft.gui.setScreen(new TitleScreen());
		}));
		addRenderableWidget(new LobbyButton(40, bottom - 15, 32, 13, Component.literal("Theme"), LobbyButton.Style.TAB,
			b -> minecraft.gui.setScreen(new ThemeScreen(this))));

		layoutSquad(party);
		// level bar (top-left): click for the pass
		levelCard = addRenderableWidget(new LobbyButton(8, TOP_BAR + 6, SIDE_W, 24, Component.empty(), LobbyButton.Style.TAB,
			b -> minecraft.gui.setScreen(new LevelScreen(this))));
		levelCard.setTooltip(Tooltip.create(Component.literal("Level " + dev.squadlobby.client.Progression.level() + ": "
			+ dev.squadlobby.client.Progression.xpIntoLevel() + "/" + dev.squadlobby.client.Progression.XP_PER_LEVEL + " XP. Coins: "
			+ dev.squadlobby.client.Progression.coins() + ". Click for the Squadfall Pass")));
		int sideX = 8 + SIDE_W + 4;
		if (dev.squadlobby.client.Progression.spinReady() || dev.squadlobby.client.Progression.pendingSpin() >= 0) { // free daily spin
			spinButton = addRenderableWidget(new LobbyButton(sideX, TOP_BAR + 6, 44, 24, Component.literal("★ SPIN"), LobbyButton.Style.ACTION,
				b -> minecraft.gui.setScreen(new SpinScreen(this))).textScale(1f));
			spinButton.setTooltip(Tooltip.create(Component.literal("Your free daily spin is ready: coins, XP or a mystery item!")));
			sideX += 48;
		} else spinButton = null;
		// alerts (red bubble = new ones): opens the Squadfall menu on ALERTS
		bell = addRenderableWidget(new LobbyButton(sideX, TOP_BAR + 6, 24, 24, Component.literal("✉"), LobbyButton.Style.PANEL,
			b -> minecraft.gui.setScreen(new SquadHubScreen(this, SquadHubScreen.Tab.ALERTS))));
		bell.setTooltip(Tooltip.create(Component.literal("Alerts: messages, invites, rewards and squad news")));
		sideX += 28;
		if (dev.squadlobby.client.Admin.isMe()) {
			addRenderableWidget(new LobbyButton(sideX, TOP_BAR + 6, 40, 14, Component.literal("ADMIN"), LobbyButton.Style.DANGER,
				b -> minecraft.gui.setScreen(new AdminScreen(this)))).setTooltip(Tooltip.create(Component.literal("Squadfall admin tools")));
		}
		layoutTopLeft(party);
		layoutTopRight(party);

		// ---- squad chat (bottom-left) ----
		{
			chatBox = addRenderableWidget(new EditBox(font, 8, bottom - 32, SIDE_W - 50, 14, Component.literal("Chat")));
			chatBox.setMaxLength(120);
			chatBox.setHint(Component.literal(party.inSquad() ? "Squad chat (@name = private)" : "@name message a friend"));
			chatBox.setValue(chatDraft);
			chatBox.setResponder(v -> chatDraft = v);
			chatBox.visible = chatOpen;
			sendButton = addRenderableWidget(new LobbyButton(8 + SIDE_W - 48, bottom - 32, 32, 14, Component.literal("SEND"), LobbyButton.Style.ACTION,
				b -> sendTyped()).textScale(1f));
			sendButton.visible = chatOpen;
			closeChatButton = addRenderableWidget(new LobbyButton(8 + SIDE_W - 14, bottom - 32, 14, 14, Component.literal("x"), LobbyButton.Style.PANEL, b -> closeChat()));
			closeChatButton.visible = chatOpen;
			closeChatButton.setTooltip(Tooltip.create(Component.literal("Close chat")));
			addRenderableWidget(new LobbyButton(74, bottom - 15, 24, 13, Component.literal("Chat"), LobbyButton.Style.TAB, b -> { if (chatOpen) closeChat(); else openChat(); }));
			addRenderableWidget(new LobbyButton(100, bottom - 15, 34, 13, Component.literal("Profile"), LobbyButton.Style.TAB,
				b -> minecraft.gui.setScreen(new ProfileScreen(this, null))));
			addRenderableWidget(new LobbyButton(136, bottom - 15, 12, 13, Component.literal("?"), LobbyButton.Style.TAB,
				b -> minecraft.gui.setScreen(new HelpScreen(this)))).setTooltip(Tooltip.create(Component.literal("How it works")));
		}

		// ---- emote + mode card + ready ----
		// EMOTE / ☺ / PHOTO under your character, kept clear of the bottom-left links and the READY card
		int ex = Math.max(152, Math.min(playerRect[0] + playerRect[2] / 2 - 64, width - CARD_W - 12 - 128));
		addRenderableWidget(new LobbyButton(ex, bottom - 20, 72, 15, Component.literal("EMOTE"),
			LobbyButton.Style.PANEL, b -> openWheel()));
		addRenderableWidget(new LobbyButton(ex + 74, bottom - 20, 16, 15, Component.literal("☺"), LobbyButton.Style.PANEL,
			b -> { reactionsOpen = !reactionsOpen; rebuildWidgets(); })).setTooltip(Tooltip.create(Component.literal("Quick reactions")));
		addRenderableWidget(new LobbyButton(ex + 92, bottom - 20, 36, 15, Component.literal("PHOTO"), LobbyButton.Style.PANEL, b -> {
			photoMode = true;
			dev.squadlobby.client.Progression.event("photo", 1);
			rebuildWidgets();
		}).textScale(1f)).setTooltip(Tooltip.create(Component.literal("Photo mode: hide the menus for a squad picture")));
		if (reactionsOpen) {
			int rx = ex + 74 + 8 - (REACTIONS.length * 46) / 2, ry = bottom - 38;
			for (int i = 0; i < REACTIONS.length; i++) {
				String r = REACTIONS[i];
				addRenderableWidget(new LobbyButton(rx + i * 46, ry, 44, 15, Component.literal(r), LobbyButton.Style.PANEL, b -> {
					PartyClient.react(r);
					reactionsOpen = false;
					rebuildWidgets();
				}));
			}
		}
		int cardX = width - CARD_W - 8;
		readyButton = addRenderableWidget(new LobbyButton(cardX, bottom - 40, CARD_W, 32, readyLabel(), LobbyButton.Style.ACTION, b -> toggleReady()));
		modeCard = addRenderableWidget(new LobbyButton(cardX, bottom - 40 - 50, CARD_W, 46, Component.empty(), LobbyButton.Style.PANEL, b -> openModes()));
		updateReadyState();
		for (LobbyAvatar a : lateInput) addWidget(a); // drag-to-spin, after every button
		lateInput.clear();
	}

	private final List<LobbyAvatar> lateInput = new ArrayList<>();
	private LobbyButton photoShot, photoExit;
	private int shotAt = -10;

	/** Photo mode: just the squad, plus SCREENSHOT and EXIT buttons (hidden in the picture itself). */
	private void initPhotoMode(PartyClient.State party) {
		layoutSquad(party);
		clearWidgets(); // keep the characters, drop the lobby buttons
		for (LobbyAvatar a : lateInput) { addRenderableOnly(a); addWidget(a); }
		lateInput.clear();
		photoShot = addWidget(new LobbyButton(width / 2 - 92, bottom - 22, 90, 16, Component.literal("SCREENSHOT"), LobbyButton.Style.ACTION, b -> shotAt = tickCount + 1).textScale(1f));
		photoExit = addWidget(new LobbyButton(width / 2 + 2, bottom - 22, 90, 16, Component.literal("EXIT PHOTO"), LobbyButton.Style.PANEL, b -> {
			photoMode = false;
			rebuildWidgets();
		}));
	}

	// ---------------------------------------------------------------- layout pieces

	/** You in the middle, squadmates (or + INVITE spots) beside you, everyone full-body and scaled to fit. */
	private void layoutSquad(PartyClient.State party) {
		int floor = bottom - 24;                                  // your feet
		int squadSize = party.party() != null ? party.party().maxSize() : PartyClient.wantedSize();
		int slotCount = Math.max(0, Math.min(MAX_SLOTS, squadSize - 1));
		int perSide = (slotCount + 1) / 2;

		// the squad lines up in the space left of the mode card; everyone is scaled together so they all fit
		int bandL = 10, bandR = width - CARD_W - 14;
		int cx = slotCount == 0 ? width / 2 : (bandL + bandR) / 2;
		float body = 0.42f;                                       // visible body width per unit of height (turned a bit)
		int gap = 8;
		float mateScale = 0.86f;
		int maxH = Math.max(90, floor - (TOP_BAR + 6));
		int fitH = (int) ((bandR - bandL - 2 * perSide * gap) / (body * (1 + 2 * perSide * mateScale)));
		int playerH = Math.max(70, Math.min(maxH, fitH));
		int mateH = (int) (playerH * mateScale);
		int mateVis = (int) (mateH * body);
		int mateFloor = floor - (int) (playerH * 0.04f);         // a step behind you

		Set<UUID> keep = new HashSet<>();
		UUID meId = minecraft.getUser().getProfileId();
		keep.add(meId);

		// you
		int pw = (int) (playerH * 0.75f);
		LobbyAvatar me = avatar(meId, SkinLibrary.lobbySkin());
		if (me != null) {
			me.emote(PartyClient::myEmote, PartyClient::myEmoteStart).glow(() -> meReadyNow() ? Theme.ACTION : dev.squadlobby.client.Progression.color(dev.squadlobby.client.Progression.PADS, dev.squadlobby.client.Progression.padId()))
				.followMouse(true).facing(24f).place(cx - pw / 2, floor - playerH, pw, playerH);
			addRenderableOnly(me);
			lateInput.add(me);
		}
		playerRect = new int[]{cx - pw / 2, floor - playerH, pw, playerH};

		slotRects.clear();
		slotMembers.clear();
		List<PartyClient.Member> others = party.others();
		var social = minecraft.getPlayerSocialManager();
		for (int i = 0; i < slotCount; i++) {
			int ring = i / 2;
			int dir = i % 2 == 0 ? -1 : 1;
			int mx = cx + dir * ((int) (playerH * body / 2) + gap + mateVis / 2 + ring * (mateVis + gap));
			int ax = mx - (int) (mateH * 0.75f) / 2, ay = mateFloor - mateH, aw = (int) (mateH * 0.75f);
			slotRects.add(new int[]{mx - mateVis / 2, ay, mateVis, mateH});
			if (i < others.size()) {
				PartyClient.Member m = others.get(i);
				slotMembers.add(m);
				UUID id = m.uuid();
				keep.add(id);
				LobbyAvatar mate = avatar(id, () -> mateSkin(id, m.name()));
				if (mate != null) {
					mate.emote(() -> liveMember(id).emote(), () -> liveMember(id).emoteStart())
						.glow(() -> liveMember(id).ready() ? Theme.ACTION : dev.squadlobby.client.Progression.color(dev.squadlobby.client.Progression.PADS, PartyClient.extraOf(id).pad()))
						.followMouse(false).facing(dir < 0 ? 36f : 12f).place(ax, ay, aw, mateH);
					addRenderableOnly(mate);
					lateInput.add(mate);
				}
				// small controls above their name tag: add friend / make leader / kick
				int bx = mx - 20, by = Math.max(TOP_BAR + 2, ay + (int) (mateH * 0.2f) - 28) - 14;
				boolean friend = false;
				try { friend = social.isFriend(id); } catch (Throwable ignored) {}
				if (!friend) {
					addRenderableWidget(new LobbyButton(bx, by, 12, 12, Component.literal("+"), LobbyButton.Style.PANEL,
						b -> sendFriendRequest(m.name()))).setTooltip(Tooltip.create(Component.literal("Add " + m.name() + " as a friend")));
				}
				String theirServer = PartyClient.serverOf(id);
				if (!theirServer.isEmpty()) { // they're playing on a server: hop straight into their game
					addRenderableWidget(new LobbyButton(mx - 30, by - 14, 60, 12, Component.literal("JOIN GAME"), LobbyButton.Style.ACTION,
						b -> ServerModes.connectTo(this, theirServer, theirServer)).textScale(1f))
						.setTooltip(Tooltip.create(Component.literal("Join " + m.name() + " on " + theirServer)));
				}
				if (party.isLeader()) {
					addRenderableWidget(new LobbyButton(bx + 14, by, 12, 12, Component.literal("♛"), LobbyButton.Style.PANEL,
						b -> PartyClient.promote(id))).setTooltip(Tooltip.create(Component.literal("Make " + m.name() + " the squad leader")));
					addRenderableWidget(new LobbyButton(bx + 28, by, 12, 12, Component.literal("x"), LobbyButton.Style.DANGER,
						b -> PartyClient.kick(id))).setTooltip(Tooltip.create(Component.literal("Remove " + m.name() + " from the squad")));
				}
			} else {
				slotMembers.add(null);
				int iw = Math.max(16, mateVis), ih = (int) (mateH * 0.72f);
				addRenderableWidget(new LobbyButton(mx - iw / 2, mateFloor - ih, iw, ih, Component.literal(iw >= 44 ? "+ INVITE" : "+"),
					LobbyButton.Style.PANEL, b -> minecraft.gui.setScreen(new InviteScreen(this))));
			}
		}
		AVATARS.keySet().retainAll(keep);
	}

	private LobbyButton levelCard, bell, spinButton;

	// ---- celebrations: floating "+XP" by the level bar, and a big LEVEL UP when you reach a new level ----
	private int lastXpSeen = -1;
	private final List<int[]> xpFloaters = new ArrayList<>();   // {amount, startTick}
	private int celebrateAt = -1000, celebrateLevel;
	private float[] confetti;

	private void tickCelebrations() {
		int xpNow = dev.squadlobby.client.Progression.xp();
		if (lastXpSeen >= 0 && xpNow > lastXpSeen) xpFloaters.add(new int[]{xpNow - lastXpSeen, tickCount});
		lastXpSeen = xpNow;
		xpFloaters.removeIf(f -> tickCount - f[1] > 50);
		int lvl = dev.squadlobby.client.Progression.level();
		int seen;
		try { seen = Integer.parseInt(dev.squadlobby.client.LobbyConfig.get("lastSeenLevel", Integer.toString(lvl)).trim()); } catch (NumberFormatException e) { seen = lvl; }
		if (lvl > seen) {
			celebrateAt = tickCount;
			celebrateLevel = lvl;
			confetti = new float[90 * 4];
			for (int i = 0; i < 90; i++) {
				confetti[i * 4] = (float) (Math.random() * width);
				confetti[i * 4 + 1] = (float) (-Math.random() * height * 0.6);
				confetti[i * 4 + 2] = (float) (Math.random() - 0.5);
				confetti[i * 4 + 3] = 1.2f + (float) Math.random() * 1.6f;
			}
		}
		if (lvl != seen || dev.squadlobby.client.LobbyConfig.get("lastSeenLevel", null) == null) dev.squadlobby.client.LobbyConfig.set("lastSeenLevel", Integer.toString(lvl));
		if (confetti != null) {
			for (int i = 0; i < confetti.length / 4; i++) {
				confetti[i * 4] += confetti[i * 4 + 2] + (float) Math.sin((tickCount + i) * 0.2) * 0.4f;
				confetti[i * 4 + 1] += confetti[i * 4 + 3];
			}
			if (tickCount - celebrateAt > 120) confetti = null;
		}
	}

	private void drawCelebrations(GuiGraphicsExtractor g, float partialTick) {
		if (levelCard != null) for (int[] f : xpFloaters) {
			float age = (tickCount - f[1] + partialTick) / 50f;
			int alpha = (int) (255 * Math.max(0, 1 - age));
			if (alpha < 10) continue;
			String s = "+" + f[0] + " XP";
			g.text(font, s, levelCard.getX() + levelCard.getWidth() - font.width(s) - 4, levelCard.getY() + levelCard.getHeight() + 2 - (int) (age * 14), (alpha << 24) | 0x5CF0B0, true);
		}
		if (confetti != null) for (int i = 0; i < confetti.length / 4; i++) {
			int x = (int) confetti[i * 4], y = (int) confetti[i * 4 + 1];
			if (y < 0 || y > height) continue;
			boolean flip = ((tickCount + i) / 4) % 2 == 0;
			g.fill(x, y, x + (flip ? 3 : 1), y + (flip ? 1 : 3), dev.squadlobby.client.Progression.hue((i * 0.137f) % 1f) & 0xFFFFFF | 0xE0000000);
		}
		int age = tickCount - celebrateAt;
		if (age >= 0 && age < 100) {
			float pop = age < 6 ? 0.6f + age * 0.1f : 1.2f - Math.min(0.2f, (age - 6) * 0.02f);
			int alpha = age > 80 ? (int) (255 * (100 - age) / 20f) : 255;
			int cy = TOP_BAR + 44;
			int ccx = Math.min(width / 2, (width - 206) / 2 + 4); // clear of the pop-ups on the right
			String big = "LEVEL " + celebrateLevel + "!";
			int bw = Math.max(font.width("New rewards unlocked - see the PASS") + 16, (int) (font.width(big) * 2.5f * pop) + 30);
			Theme.round(g, ccx - bw / 2, cy - 8, bw, 46, 8, (alpha * 7 / 8 << 24) | 0x141020, (alpha * 7 / 8 << 24) | 0x0A0814);
			Theme.roundOutline(g, ccx - bw / 2, cy - 8, bw, 46, 8, (alpha << 24) | 0xFFD54A);
			Theme.bigCenteredText(g, font, big, ccx, cy - 2, 2.5f * pop, (alpha << 24) | 0xFFD54A);
			g.centeredText(font, "New rewards unlocked - see the PASS", ccx, cy + 26, (alpha << 24) | 0xFFFFFF);
		}
	}

	/** Below the level bar: invites, join requests, LEAVE SQUAD. */
	private int topLeftY() { return TOP_BAR + 36; }

	private void layoutTopLeft(PartyClient.State party) {
		int by = topLeftY();
		if (!party.invites().isEmpty()) {
			PartyClient.Invite inv = party.invites().getFirst();
			addRenderableWidget(new LobbyButton(14, by + 22, 64, 16, Component.literal("JOIN"), LobbyButton.Style.ACTION,
				b -> PartyClient.accept(inv.partyId())).textScale(1f));
			addRenderableWidget(new LobbyButton(82, by + 22, 40, 16, Component.literal("NO"), LobbyButton.Style.PANEL,
				b -> PartyClient.decline(inv.partyId())));
			by += 48;
		}
		List<String> requests = PartyClient.joinRequests();
		if (!requests.isEmpty()) {
			String who = requests.getFirst();
			addRenderableWidget(new LobbyButton(14, by + 22, 64, 16, Component.literal("ACCEPT"), LobbyButton.Style.ACTION,
				b -> PartyClient.answerJoinRequest(who, true)).textScale(1f));
			addRenderableWidget(new LobbyButton(82, by + 22, 40, 16, Component.literal("NO"), LobbyButton.Style.PANEL,
				b -> PartyClient.answerJoinRequest(who, false)));
			by += 48;
		}
		if (party.inSquad()) {
			addRenderableWidget(new LobbyButton(8, by, 80, 16, Component.literal("LEAVE SQUAD"), LobbyButton.Style.PANEL, b -> {
				readyTicks = -1;
				PartyClient.leave();
			}));
		}
	}

	private void layoutTopRight(PartyClient.State party) {
		int squadSize = party.party() != null ? party.party().maxSize() : PartyClient.wantedSize();
		int sx0 = width - CARD_W - 8;
		int minSize = Math.max(1, party.party() != null ? party.party().members().size() : 1);
		boolean can = party.canLead();
		LobbyButton down = addRenderableWidget(new LobbyButton(sx0, TOP_BAR + 6, 16, 14, Component.literal("<"), LobbyButton.Style.PANEL,
			b -> PartyClient.setSize(Math.max(minSize, squadSize - 1))));
		LobbyButton up = addRenderableWidget(new LobbyButton(sx0 + CARD_W - 16, TOP_BAR + 6, 16, 14, Component.literal(">"), LobbyButton.Style.PANEL,
			b -> PartyClient.setSize(Math.min(PartyClient.MAX_SIZE, squadSize + 1))));
		sizeLabelX = sx0 + CARD_W / 2;
		down.active = can && squadSize > minSize;
		up.active = can && squadSize < PartyClient.MAX_SIZE;
		if (!can) {
			Tooltip tip = Tooltip.create(Component.literal("Only the leader can change squad size"));
			down.setTooltip(tip);
			up.setTooltip(tip);
		} else if (squadSize <= minSize && minSize > 1) {
			down.setTooltip(Tooltip.create(Component.literal(minSize + " people are in your squad")));
		}
		if (party.party() != null && !party.party().code().isEmpty() && squadSize > 1) {
			String code = party.party().code();
			addRenderableWidget(new LobbyButton(width - 8 - 40, TOP_BAR + 24, 40, 14, Component.literal("COPY"), LobbyButton.Style.PANEL, b -> {
				minecraft.keyboardHandler.setClipboard(code);
				PartyClient.say("Squad code " + code + " copied. Send it to your friends!");
			}));
		}
		if (party.inSquad()) {
			boolean all = party.party().allLead();
			LobbyButton lead = addRenderableWidget(new LobbyButton(sx0, TOP_BAR + 42, CARD_W, 14,
				Component.literal(all ? "Everyone leads: ON" : "Everyone leads: OFF"), LobbyButton.Style.PANEL,
				b -> PartyClient.setAllLead(!all)).selected(all));
			lead.active = party.isLeader();
			lead.setTooltip(Tooltip.create(Component.literal(party.isLeader()
				? "Let everyone in the squad pick the mode and size"
				: "The leader can let everyone pick the mode")));
		}
		if (party.party() != null && squadSize > 1) { // public squad: friends join with one click
			boolean pub = party.party().open();
			LobbyButton p = addRenderableWidget(new LobbyButton(sx0, TOP_BAR + (party.inSquad() ? 58 : 42), CARD_W, 14,
				Component.literal(pub ? "Public squad: ON" : "Public squad: OFF"), LobbyButton.Style.PANEL,
				b -> PartyClient.setPublic(!pub)).selected(pub));
			p.active = party.isLeader();
			p.setTooltip(Tooltip.create(Component.literal(party.isLeader()
				? (pub ? "Friends can join with one click. Turn off for invite-only" : "Turn on so friends can join without an invite (they can still ask to join)")
				: "The leader decides if the squad is public")));
		}
	}

	/** Reuse the character for this player if we already made one. */
	private LobbyAvatar avatar(UUID id, Supplier<PlayerSkin> skin) {
		LobbyAvatar a = AVATARS.get(id);
		if (a == null) {
			a = LobbyAvatar.create(10, 10, skin);
			if (a == null) { modelsMissing = true; return null; } // game still starting up: retry in tick()
			AVATARS.put(id, a);
		}
		return a;
	}

	/** Their Locker skin (shared live), else their real Minecraft skin, else the default while it loads. */
	private PlayerSkin mateSkin(UUID id, String name) {
		PlayerSkin shared = PartyClient.skinOf(id);
		if (shared != null) return shared;
		SkinFetcher.Fetched real = SkinFetcher.get(id);
		if (real != null) return real.skin();
		return ACCOUNT_SKINS.computeIfAbsent(id, u -> minecraft.getSkinManager().createLookup(new GameProfile(u, name), false)).get();
	}

	public static String sizeName(int size) {
		return switch (size) {
			case 1 -> "SOLO";
			case 2 -> "DUO";
			case 3 -> "TRIO";
			case 4 -> "SQUAD";
			default -> "SQUAD OF " + size;
		};
	}

	static void sendFriendRequest(String name) {
		try {
			net.minecraft.client.Minecraft.getInstance().getPlayerSocialManager().sendFriendRequest(name).whenComplete((res, err) ->
				PartyClient.say(err == null ? "Friend request sent to " + name : "Couldn't send friend request"));
		} catch (Throwable t) {
			PartyClient.say("Friends need a signed-in Microsoft account");
		}
		dev.squadlobby.client.party.Friends.add(name);
	}

	private int tab(int x, String label, boolean selected, java.util.function.Consumer<LobbyButton> action) {
		int w = font.width(label) + 8;
		addRenderableWidget(new LobbyButton(x, barY, w, BAR_H, Component.literal(label), LobbyButton.Style.TAB, action).selected(selected));
		return w;
	}

	private void openModes() {
		PartyClient.State s = PartyClient.state();
		if (s.inSquad() && !s.canLead()) {
			PartyClient.say("Your squad leader picks the mode");
			return;
		}
		minecraft.gui.setScreen(new ModeSelectScreen(this));
	}

	private void openWheel() {
		minecraft.gui.setScreen(new EmoteWheelScreen(this));
	}

	private static final PartyClient.Member NOBODY = new PartyClient.Member(new UUID(0, 0), "", false, false, "", 0, false);

	/** "@name text" = private message (works even if they're in a game); anything else = squad chat. */
	private static void sendChatLine(String raw, PartyClient.State party) {
		String text = raw.strip();
		if (text.isEmpty()) return;
		if (text.startsWith("@")) {
			String[] p = text.substring(1).split(" ", 2);
			if (p.length < 2 || p[0].isBlank() || p[1].isBlank()) { PartyClient.say("Type @name then your message"); return; }
			PartyClient.dm(p[0], p[1]);
			return;
		}
		PartyClient.chat(text); // shows in your chat right away (and goes to your squad if you have one)
		if (!party.inSquad()) PartyClient.note("Nobody in your squad yet - invite friends, or type @name message to message one");
	}

	private boolean meReadyNow() {
		PartyClient.State s = PartyClient.state();
		return countdownSeconds() >= 0 || (s.inSquad() && s.meReady());
	}

	/** The squadmate's current state (ready, emote), straight from the live squad. */
	private static PartyClient.Member liveMember(UUID id) {
		PartyClient.State s = PartyClient.state();
		if (s.party() != null) for (PartyClient.Member m : s.party().members()) if (m.uuid().equals(id)) return m;
		return NOBODY;
	}

	private static String signature(PartyClient.State s) {
		StringBuilder sb = new StringBuilder();
		if (s.party() != null) {
			sb.append(s.party().id()).append(s.party().leader()).append(s.party().maxSize()).append(s.party().code()).append(s.party().allLead()).append(s.party().open());
			for (PartyClient.Member m : s.party().members()) sb.append(m.uuid()).append(m.inGame()).append(PartyClient.serverOf(m.uuid()));
		}
		for (PartyClient.Invite i : s.invites()) sb.append('i').append(i.partyId());
		for (String r : PartyClient.joinRequests()) sb.append('r').append(r);
		return sb.toString();
	}

	// ---------------------------------------------------------------- keys

	@Override
	public boolean keyPressed(KeyEvent event) {
		boolean typing = getFocused() instanceof EditBox;
		boolean enter = event.key() == KEY_ENTER || event.key() == KEY_NUMPAD_ENTER;
		if (chatBox != null && (getFocused() == chatBox || chatBox.isFocused())) {
			if (enter) {
				sendTyped();
				return true;
			}
			if (event.key() == KEY_ESCAPE) {
				closeChat();
				return true;
			}
		}
		if (!typing && chatBox != null && (enter || event.key() == KEY_T)) {
			openChat();
			return true;
		}
		lastInput = System.currentTimeMillis();
		if (photoMode) { photoMode = false; rebuildWidgets(); return true; } // any key leaves photo mode
		if (!typing && event.key() == KEY_B) { openWheel(); return true; }
		if (!typing && event.key() == KEY_H) {
			photoMode = true;
			dev.squadlobby.client.Progression.event("photo", 1);
			rebuildWidgets();
			return true;
		}
		return super.keyPressed(event);
	}

	private void sendTyped() {
		if (chatBox == null) return;
		sendChatLine(chatBox.getValue(), PartyClient.state());
		chatBox.setValue("");
		chatDraft = "";
		openChat(); // stays open for the next message (close it with x or Chat)
	}

	private void openChat() {
		if (chatBox == null) return;
		chatOpen = true;
		chatBox.visible = true;
		if (sendButton != null) sendButton.visible = true;
		if (closeChatButton != null) closeChatButton.visible = true;
		setFocused(chatBox);
		chatBox.setFocused(true);
	}

	private void closeChat() {
		chatOpen = false;
		if (chatBox == null) return;
		chatBox.setFocused(false);
		chatBox.visible = false;
		if (sendButton != null) sendButton.visible = false;
		if (closeChatButton != null) closeChatButton.visible = false;
		setFocused(null);
	}

	// ---------------------------------------------------------------- ready / countdown

	/** Same as clicking the READY button. */
	public void pressReady() {
		toggleReady();
	}

	/**
	 * Solo: READY starts your own countdown. In a squad: everyone (leader too) presses READY;
	 * when the whole squad is ready one countdown runs for all of you and you drop in together.
	 */
	private void toggleReady() {
		PartyClient.State s = PartyClient.state();
		if (s.inSquad()) {
			if (s.party().modeIp().isEmpty() && s.canLead()) {
				if (!ServerModes.hasSelection()) { minecraft.gui.setScreen(new ModeSelectScreen(this)); return; }
				PartyClient.say("Setting the mode... press READY again in a second");
				return;
			}
			if (s.party().modeIp().isEmpty()) {
				PartyClient.say("Waiting for your leader to pick a mode");
				return;
			}
			if (!s.meReady() && ServerModes.isWorld(s.party().modeIp())) dev.squadlobby.client.Progression.event("world", 1);
			PartyClient.setReady(!s.meReady());
		} else if (readyTicks >= 0) {
			readyTicks = -1;
		} else if (!ServerModes.hasSelection()) {
			minecraft.gui.setScreen(new ModeSelectScreen(this));
		} else {
			if (ServerModes.isWorld(ServerModes.selectedIp())) dev.squadlobby.client.Progression.event("world", 1);
			readyTicks = READY_COUNTDOWN_TICKS;
		}
		updateReadyState();
	}

	/** Seconds left on the countdown (solo or squad), or -1 when none is running. */
	private int countdownSeconds() {
		if (PartyClient.state().inSquad()) {
			long ms = PartyClient.countdownMillis();
			return ms < 0 ? -1 : (int) (ms / 1000) + 1;
		}
		return readyTicks < 0 ? -1 : readyTicks / 20 + 1;
	}

	private Component readyLabel() {
		PartyClient.State s = PartyClient.state();
		int secs = countdownSeconds();
		if (s.inSquad()) {
			int total = s.party().members().size();
			if (secs >= 0) return Component.literal("CANCEL " + secs);
			if (s.party().modeIp().isEmpty()) return Component.literal(s.canLead() ? "PICK MODE" : "WAITING");
			return Component.literal(s.meReady() ? "UNREADY " + s.readyCount() + "/" + total : "READY " + s.readyCount() + "/" + total);
		}
		if (secs >= 0) return Component.literal("CANCEL " + secs);
		if (!ServerModes.hasSelection()) return Component.literal("PICK MODE");
		return Component.literal("READY");
	}

	private void updateReadyState() {
		if (readyButton != null) readyButton.setMessage(readyLabel());
	}

	@Override
	public void tick() {
		tickCount++;
		tickCelebrations();
		if (tickCount % 40 == 5 && !photoMode) dev.squadlobby.client.party.Gifts.showIfWaiting(); // gifts you got while playing
		if (photoMode && tickCount == shotAt + 1) {
			net.minecraft.client.Screenshot.grab(minecraft.gameDirectory, minecraft.gameRenderer.mainRenderTarget(),
				msg -> PartyClient.say("Screenshot saved to your screenshots folder!"));
		}
		if (photoMode) return;
		// AFK after 3 minutes without touching anything (your squad sees it)
		PartyClient.setAfk(System.currentTimeMillis() - lastInput > 180_000);
		int secsLeft = countdownSeconds();
		if (secsLeft >= 0 && secsLeft != lastBeep && secsLeft <= 3) dev.squadlobby.client.Sfx.countdown(secsLeft);
		lastBeep = secsLeft;
		ServerModes.tick();

		if (modelsMissing && tickCount % 10 == 0) {
			rebuildWidgets(); // player models are probably loaded now
			if (chatOpen) openChat(); // never steal the chat box while you're typing
			return;
		}
		PartyClient.State s = PartyClient.state();
		String sig = signature(s);
		if (!sig.equals(squadSignature)) {
			rebuildWidgets(); // squad changed: re-lay out (characters are reused, so this is smooth)
			if (chatOpen) openChat();
			return;
		}

		// solo countdown (squad countdowns are run by PartyClient so everyone drops at once)
		if (readyTicks >= 0) {
			if (s.inSquad()) {
				readyTicks = -1;
			} else if (--readyTicks < 0) {
				String ip = ServerModes.selectedIp();
				if (!ip.isEmpty()) {
					ServerModes.launch(this, ip, ServerModes.selectedName());
					return;
				}
			}
		}
		updateReadyState();
	}

	@Override
	public void mouseMoved(double x, double y) {
		lastInput = System.currentTimeMillis();
		super.mouseMoved(x, y);
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		lastInput = System.currentTimeMillis();
		if (photoMode && tickCount <= shotAt + 2) return true; // taking the picture
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ---------------------------------------------------------------- drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		Theme.background(g, width, height, tickCount + partialTick);
		if (photoMode) return;
		g.fillGradient(0, barY, width, TOP_BAR, 0xC0000000, 0x90000000);
		g.fill(0, TOP_BAR, width, TOP_BAR + 1, (Theme.ACCENT & 0xFFFFFF) | 0x50000000);
		// soft floor shadow under the squad so everyone looks grounded
		int fy = bottom - 24;
		g.fillGradient(0, fy - 30, width, fy + 6, 0x00000000, 0x30000000);
		int by = topLeftY();
		if (!PartyClient.state().invites().isEmpty()) { Theme.panel(g, 8, by, 150, 44, true); by += 48; }
		if (!PartyClient.joinRequests().isEmpty()) Theme.panel(g, 8, by, 150, 44, true);
		PartyClient.State s = PartyClient.state();
		if (!s.inSquad() && !chatOpen && PartyClient.chatLines().isEmpty() && (s.party() == null || s.party().maxSize() <= 1)) Theme.panel(g, 8, bottom - 82, SIDE_W, 64, false);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		if (photoMode) { // just the scene and the squad
			for (LobbyAvatar a : AVATARS.values()) if (a.getWidth() > 10) a.extractRenderState(g, mouseX, mouseY, partialTick);
			if (tickCount > shotAt + 2) { // buttons stay out of the picture
				g.text(font, "PHOTO MODE", 6, 6, 0x90FFFFFF, true);
				if (photoShot != null) photoShot.extractRenderState(g, mouseX, mouseY, partialTick);
				if (photoExit != null) photoExit.extractRenderState(g, mouseX, mouseY, partialTick);
				String msg = PartyClient.message();
				if (!msg.isEmpty()) g.centeredText(font, msg, width / 2, bottom - 36, Theme.TEXT);
			}
			return;
		}
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		PartyClient.State party = PartyClient.state();

		Theme.bigText(g, font, "SQUAD", 8, barY + 5, 1.5f, Theme.ACCENT);
		int unreadAll = PartyClient.totalUnread();
		if (unreadAll > 0) { // red bubble on FRIENDS: you have messages
			String n = unreadAll > 9 ? "9+" : Integer.toString(unreadAll);
			int bw = font.width(n) + 6, bx = friendsTabX + friendsTabW - bw + 1, by = barY + 2;
			Theme.round(g, bx, by, bw, 10, 4, Theme.DANGER, 0xFFB0213D);
			g.centeredText(font, n, bx + bw / 2, by + 1, Theme.TEXT);
		}
		Theme.bigText(g, font, "FALL", 53, barY + 5, 1.5f, Theme.TEXT);

		// your name tag, just above your head
		String name = minecraft.getUser().getName();
		boolean ready = meReadyNow();
		boolean leader = party.inSquad() && party.isLeader();
		int cx = width / 2;
		int pcx = playerRect[0] + playerRect[2] / 2;
		int headTop = playerRect[1] + (int) (playerRect[3] * 0.2f);
		int tagY = Math.max(TOP_BAR + 3, headTop - 28);
		String chip = leader ? (ready ? "READY  (LEADER)" : "LEADER") : (ready ? "READY" : "NOT READY");
		nameTag(g, name, chip, pcx, tagY, ready ? Theme.ACTION : leader ? 0xFFFFD84A : Theme.TEXT_DIM, leader, party.you());
		PartyClient.ChatLine mine = party.you() == null ? null : PartyClient.recentChatFrom(party.you(), 5000);
		if (mine != null) bubble(g, mine.text(), pcx, tagY - 4);
		drawReaction(g, party.you(), pcx, tagY);

		int squadSize = party.party() != null ? party.party().maxSize() : PartyClient.wantedSize();
		g.centeredText(font, sizeName(squadSize), sizeLabelX, TOP_BAR + 9, Theme.TEXT);

		// squadmates: tag over the head, chat bubble above that, emote name under the feet
		for (int i = 0; i < slotRects.size(); i++) {
			PartyClient.Member slot = slotMembers.get(i);
			if (slot == null) continue;
			PartyClient.Member m = liveMember(slot.uuid());
			if (m == NOBODY) m = slot;
			int[] r = slotRects.get(i);
			int mx = r[0] + r[2] / 2;
			boolean isLeader = party.party() != null && party.party().leader().equals(m.uuid());
			String st = !m.online() ? "AWAY" : m.inGame() ? "IN GAME" : m.ready() ? "READY" : "NOT READY";
			int sc = !m.online() ? 0xFF888888 : m.inGame() ? 0xFFFFB347 : m.ready() ? Theme.ACTION : Theme.TEXT_DIM;
			int ty = Math.max(TOP_BAR + 3, r[1] + (int) (r[3] * 0.2f) - 28);
			PartyClient.Extra ex = PartyClient.extraOf(m.uuid());
			if (ex.afk() && m.online() && !m.inGame()) { st = "AFK"; sc = 0xFF9A94C8; }
			nameTag(g, Theme.trim(font, m.name(), Math.max(40, r[2] + 30)), st, mx, ty, sc, isLeader, m.uuid());
			drawReaction(g, m.uuid(), mx, ty);
			PartyClient.ChatLine said = PartyClient.recentChatFrom(m.uuid(), 5000);
			if (said != null) bubble(g, said.text(), mx, ty - 16);
		}

		// level bar
		if (levelCard != null) dev.squadlobby.client.ui.ProfileArt.levelBar(g, font, levelCard.getX(), levelCard.getY(), levelCard.getWidth(), levelCard.isHovered());

		// invite / join-request banners
		int by = topLeftY();
		if (!party.invites().isEmpty()) {
			PartyClient.Invite inv = party.invites().getFirst();
			g.text(font, Theme.trim(font, inv.from(), 140), 14, by + 4, Theme.ACCENT, true);
			g.text(font, "invited you to their squad", 14, by + 13, Theme.TEXT, false);
			by += 48;
		}
		List<String> reqs = PartyClient.joinRequests();
		if (!reqs.isEmpty()) {
			g.text(font, Theme.trim(font, reqs.getFirst(), 140), 14, by + 4, Theme.ACCENT, true);
			g.text(font, "wants to join your squad", 14, by + 13, Theme.TEXT, false);
		}

		// squad code + offline warning
		if (party.party() != null && !party.party().code().isEmpty() && party.party().maxSize() > 1) {
			String code = "CODE: " + party.party().code();
			g.text(font, code, width - 8 - 44 - font.width(code), TOP_BAR + 27, Theme.ACCENT, true);
		}
		if (PartyClient.status() == PartyClient.Status.OFFLINE || PartyClient.status() == PartyClient.Status.BANNED) {
			String s = PartyClient.status() == PartyClient.Status.BANNED ? "Banned from Squadfall online play" : "Squads offline (no internet?)";
			g.text(font, s, width - font.width(s) - 8, TOP_BAR + 76, Theme.DANGER, true);
		}

		// bottom-left: squad chat when you have a squad, otherwise news
		if (party.inSquad() || chatOpen || !PartyClient.chatLines().isEmpty() || (party.party() != null && party.party().maxSize() > 1)) drawChat(g, party);
		else drawNews(g);

		drawModeCard(g, party);

		String msg = PartyClient.message();
		if (!msg.isEmpty()) { // toast
			int mw = font.width(msg) + 16;
			int my = bottom - 112;
			Theme.round(g, cx - mw / 2, my, mw, 15, 5, 0xE0101018, 0xE0101018);
			Theme.roundOutline(g, cx - mw / 2, my, mw, 15, 5, (Theme.ACCENT & 0xFFFFFF) | 0xC0000000);
			g.centeredText(font, msg, cx, my + 4, Theme.TEXT);
		}
		if (countdownSeconds() >= 0) {
			String s = (party.inSquad() ? "SQUAD DROPS IN " : "LAUNCHING IN ") + countdownSeconds();
			Theme.bigCenteredText(g, font, s, cx, bottom - 58, 2f, Theme.ACTION);
		}
		// red bubble on the alerts bell
		int alerts = dev.squadlobby.client.ui.Notify.unread();
		if (bell != null && alerts > 0) {
			String n = alerts > 9 ? "9+" : Integer.toString(alerts);
			int bw = font.width(n) + 6, bx = bell.getX() + bell.getWidth() - bw + 3, by2 = bell.getY() - 3;
			Theme.round(g, bx, by2, bw, 10, 4, Theme.DANGER, 0xFFB0213D);
			g.centeredText(font, n, bx + bw / 2, by2 + 1, Theme.TEXT);
		}
		// the spin button glows while it's ready
		if (spinButton != null) {
			float p = 0.5f + 0.5f * (float) Math.sin((tickCount + partialTick) * 0.25f);
			Theme.roundOutline(g, spinButton.getX() - 1, spinButton.getY() - 1, spinButton.getWidth() + 2, spinButton.getHeight() + 2, 6, ((int) (0x60 + 0x9F * p) << 24) | 0xFFD54A);
		}
		drawCelebrations(g, partialTick);
	}

	private void drawNews(GuiGraphicsExtractor g) {
		int nx = 8, ny = bottom - 82;
		g.text(font, "NEWS", nx + 6, ny + 6, Theme.ACCENT, true);
		int slot = (tickCount / 140) % (NEWS.length + 1);
		String news = slot == 0 ? dev.squadlobby.client.theme.ThemeManager.current().greeting : NEWS[slot - 1];
		g.textWithWordWrap(font, Component.literal(news), nx + 6, ny + 18, SIDE_W - 12, slot == 0 ? Theme.ACCENT : Theme.TEXT, true);
	}

	/** Chat feed above the chat box: newest at the bottom, old lines fade unless you're typing. */
	private void drawChat(GuiGraphicsExtractor g, PartyClient.State party) {
		List<PartyClient.ChatLine> lines = PartyClient.chatLines();
		boolean open = chatBox != null && chatOpen;
		long now = System.currentTimeMillis();
		int y = open ? bottom - 36 : bottom - 18;
		int shown = 0;
		int maxLines = open ? 8 : 5;
		for (int i = lines.size() - 1; i >= 0 && shown < maxLines; i--) {
			PartyClient.ChatLine c = lines.get(i);
			long age = now - c.time();
			if (!open && age > 12_000) break;
			int alpha = open ? 0xFF : (int) Math.max(0, Math.min(255, 255 - (age - 9_000) / 12f));
			if (alpha < 12) break;
			String text = c.system() ? c.text() : c.name() + ": " + c.text();
			List<net.minecraft.util.FormattedCharSequence> wrapped = font.split(Component.literal(text), SIDE_W - 6);
			for (int k = wrapped.size() - 1; k >= 0 && shown < maxLines; k--) {
				y -= 10;
				g.fill(8, y - 1, 8 + SIDE_W, y + 9, (Math.min(alpha, 0x90) << 24));
				int col = c.system() ? (Theme.ACCENT & 0xFFFFFF) : 0xFFFFFF;
				g.text(font, wrapped.get(k), 11, y, (alpha << 24) | col, false);
				shown++;
			}
		}
		if (lines.isEmpty() && !open && party.inSquad()) {
			g.text(font, "Click Chat to talk to your squad", 10, bottom - 28, Theme.TEXT_DIM, true);
		}
	}

	/** Speech bubble centred over (cx, bottomY). */
	private void bubble(GuiGraphicsExtractor g, String text, int cx, int bottomY) {
		String t = Theme.trim(font, text, 150);
		int w = font.width(t) + 10, h = 13;
		int x0 = cx - w / 2, y0 = bottomY - h - 3;
		Theme.round(g, x0, y0, w, h, 4, 0xF0FFFFFF, 0xF0E8E8F0);
		g.fill(cx - 2, y0 + h, cx + 2, y0 + h + 1, 0xF0E8E8F0);
		g.fill(cx - 1, y0 + h + 1, cx + 1, y0 + h + 2, 0xF0E8E8F0);
		g.text(font, t, x0 + 5, y0 + 3, 0xFF15121F, false);
	}

	/** Name plate: rounded dark pill with an accent underline, crown for the leader, status chip below. */
	/** A reaction floats up and fades out over 2.5 seconds. */
	private void drawReaction(GuiGraphicsExtractor g, UUID who, int cx, int tagY) {
		PartyClient.ChatLine r = PartyClient.reactionOf(who);
		if (r == null) return;
		float age = (System.currentTimeMillis() - r.time()) / 2500f;
		int y = tagY - 18 - (int) (age * 26);
		int alpha = (int) (255 * Math.min(1f, (1f - age) * 2.5f));
		if (alpha < 10) return;
		float pop = age < 0.12f ? 1.6f - age * 3f : 1.25f;
		int w = (int) (font.width(r.text()) * pop);
		g.pose().pushMatrix();
		g.pose().translate(cx - w / 2f, y);
		g.pose().scale(pop, pop);
		g.text(font, r.text(), 0, 0, (alpha << 24) | 0xFFE14A, true);
		g.pose().popMatrix();
	}

	private void nameTag(GuiGraphicsExtractor g, String name, String status, int cx, int y, int statusColor, boolean crown, UUID who) {
		PartyClient.Extra extra = PartyClient.extraOf(who);
		int tagColor = dev.squadlobby.client.Progression.color(dev.squadlobby.client.Progression.TAGS, extra.tag());
		if (tagColor == 0) tagColor = Theme.TEXT;
		String lv = Integer.toString(extra.level());
		int lw = font.width(lv) + 6;
		int nw = font.width(name) + (crown ? 16 : 12);
		int x0 = cx - nw / 2;
		Theme.round(g, x0, y, nw, 13, 4, 0xD0101018, 0xD0101018);
		g.fill(x0 + 4, y + 12, x0 + nw - 4, y + 13, Theme.ACCENT);
		int tx = x0 + 6;
		if (crown) { // tiny pixel crown
			int c = 0xFFFFD84A;
			g.fill(tx, y + 5, tx + 7, y + 9, c);
			g.fill(tx, y + 3, tx + 1, y + 5, c);
			g.fill(tx + 3, y + 3, tx + 4, y + 5, c);
			g.fill(tx + 6, y + 3, tx + 7, y + 5, c);
			tx += 9;
		}
		g.text(font, name, tx, y + 3, tagColor, true);
		// level badge on the left of the name plate
		Theme.round(g, x0 - lw - 2, y + 1, lw, 11, 4, Theme.ACCENT, Theme.shade(Theme.ACCENT, 0.7f));
		g.text(font, lv, x0 - lw + 1, y + 3, Theme.TEXT_DARK, false);
		if (extra.admin()) dev.squadlobby.client.ui.ProfileArt.pill(g, font, "ADMIN", x0 + nw + 2, y + 1, 0xFFFF4D6D);
		int sw = font.width(status) + 10;
		Theme.round(g, cx - sw / 2, y + 15, sw, 11, 4, (statusColor & 0x00FFFFFF) | 0x38000000, (statusColor & 0x00FFFFFF) | 0x38000000);
		Theme.roundOutline(g, cx - sw / 2, y + 15, sw, 11, 4, (statusColor & 0x00FFFFFF) | 0x90000000);
		g.centeredText(font, status, cx, y + 17, statusColor);
	}

	private void drawModeCard(GuiGraphicsExtractor g, PartyClient.State party) {
		int x = modeCard.getX(), y = modeCard.getY(), w = modeCard.getWidth();
		boolean squad = party.inSquad();
		g.text(font, squad && !party.canLead() ? "MODE (picked by leader)" : "MODE", x + 4, y - 10, Theme.TEXT_DIM, true);

		ServerModes.Mode mode;
		String title;
		if (squad) {
			String ip = party.party().modeIp();
			if (ip.isEmpty()) {
				g.text(font, party.canLead() ? "Click to pick a mode" : "Leader hasn't picked yet", x + 8, y + 18, Theme.TEXT_DIM, false);
				return;
			}
			mode = ServerModes.byIp(ip);
			title = party.party().modeName().isEmpty() ? ip : party.party().modeName();
			if (ServerModes.isWorld(ip)) { drawWorldCard(g, x, y, w, title, party.isLeader()); return; }
		} else {
			String ip = ServerModes.selectedIp();
			if (ServerModes.isWorld(ip)) { drawWorldCard(g, x, y, w, ServerModes.selectedName(), true); return; }
			mode = ServerModes.selected();
			title = mode == null ? null : mode.data.name;
		}

		if (title == null) {
			g.text(font, "No servers yet", x + 8, y + 10, Theme.TEXT, true);
			g.text(font, "Click to add one", x + 8, y + 24, Theme.TEXT_DIM, false);
			return;
		}
		int tx = x + 44;
		if (mode != null) {
			drawIcon(g, mode, x + 6, y + 7, 32);
			String motd = mode.data.motd == null ? "" : mode.data.motd.getString().split("\n")[0].trim();
			g.text(font, Theme.trim(font, motd, w - 48), tx, y + 19, Theme.TEXT_DIM, false);
			g.text(font, Theme.trim(font, statusLine(mode.data), w - 48), tx, y + 31, statusColor(mode.data), false);
		} else {
			drawLetterIcon(g, title, x + 6, y + 7, 32);
			g.text(font, Theme.trim(font, party.party().modeIp(), w - 48), tx, y + 19, Theme.TEXT_DIM, false);
		}
		g.text(font, Theme.trim(font, title, w - 48), tx, y + 7, Theme.TEXT, true);
	}

	private void drawWorldCard(GuiGraphicsExtractor g, int x, int y, int w, String name, boolean host) {
		Theme.round(g, x + 6, y + 7, 32, 32, 5, 0xFF5CB84A, 0xFF6B4A2A);
		g.fill(x + 6, y + 17, x + 38, y + 19, 0xFF4A9A3A);
		Theme.bigCenteredText(g, font, name.isEmpty() ? "W" : name.substring(0, 1).toUpperCase(), x + 22, y + 16, 1.5f, Theme.TEXT);
		int tx = x + 44;
		g.text(font, Theme.trim(font, name, w - 48), tx, y + 7, Theme.TEXT, true);
		g.text(font, Theme.trim(font, "Singleplayer world", w - 48), tx, y + 19, Theme.TEXT_DIM, false);
		g.text(font, Theme.trim(font, host ? (PartyClient.state().inSquad() ? "You host  •  same Wi-Fi" : "Ready to play") : "Leader hosts  •  same Wi-Fi", w - 48), tx, y + 31, Theme.ACTION, false);
	}

	static void drawIcon(GuiGraphicsExtractor g, ServerModes.Mode mode, int x, int y, int size) {
		Identifier tex = mode.iconTexture();
		if (tex != null) {
			g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0f, 0f, size, size, size, size);
		} else {
			drawLetterIcon(g, mode.data.name, x, y, size);
		}
	}

	static void drawLetterIcon(GuiGraphicsExtractor g, String name, int x, int y, int size) {
		Theme.round(g, x, y, size, size, 5, 0xFF3EE6FF, 0xFF8A5CFF);
		String letter = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
		Theme.bigCenteredText(g, net.minecraft.client.Minecraft.getInstance().font, letter, x + size / 2, y + size / 2 - 8, 2f, Theme.TEXT);
	}

	static String statusLine(ServerData data) {
		return switch (data.state()) {
			case SUCCESSFUL -> (data.players != null ? data.players.online() + " playing" : "Online") + "  •  " + data.ping + "ms";
			case INCOMPATIBLE -> "Different version";
			case UNREACHABLE -> "Offline";
			default -> "Checking...";
		};
	}

	static int statusColor(ServerData data) {
		return switch (data.state()) {
			case SUCCESSFUL -> Theme.ACTION;
			case INCOMPATIBLE -> 0xFFFFB347;
			case UNREACHABLE -> Theme.DANGER;
			default -> Theme.TEXT_DIM;
		};
	}
}
