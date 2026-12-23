package dev.squadlobby.client.screen;

import dev.squadlobby.client.Progression;
import dev.squadlobby.client.party.Friends;
import dev.squadlobby.client.party.PartyClient;
import dev.squadlobby.client.party.Profile;
import dev.squadlobby.client.party.Social;
import dev.squadlobby.client.skins.SkinFetcher;
import dev.squadlobby.client.skins.SkinLibrary;
import dev.squadlobby.client.ui.Emotes;
import dev.squadlobby.client.ui.LobbyAvatar;
import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.ProfileArt;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A profile card with the player standing on it (doing their favourite emote).
 * Yours: LOOK (title, banner, avatar frame, card effect, name colour, glow pad, favourite emote) and
 * ABOUT (bio, and what friends can see: your server, most played server, level, online status).
 * Someone else's: what they're up to, and message / invite / join / add / mute / block.
 */
public class ProfileScreen extends Screen {
	private static boolean aboutTab;
	private final Screen parent;
	private final String name;   // null = you
	private EditBox bioBox;
	private int tickCount;
	private String status = "";
	private final long openedAt = System.currentTimeMillis();
	private LobbyAvatar model;

	public ProfileScreen(Screen parent, String name) {
		super(Component.literal("Profile"));
		this.parent = parent;
		this.name = name == null || name.equalsIgnoreCase(Minecraft.getInstance().getUser().getName()) ? null : name;
	}

	private boolean mine() { return name == null; }

	private int cardW() { return Math.min(230, width / 2 - 20); }
	private int cardX() { return Math.max(10, width / 4 - cardW() / 2); }
	private int cardH() { return Math.min(height - 86, 200); }
	private int rightX() { return cardX() + cardW() + 16; }
	private int rightW() { return width - rightX() - 12; }
	private int modelW() { return Math.max(40, Math.min(70, cardW() / 3)); }

	@Override
	protected void init() {
		labels.clear();
		lockedCount = 0;
		if (!mine()) PartyClient.watch(name);
		addRenderableWidget(new LobbyButton(12, height - 26, 70, 18, Component.literal("< BACK"), LobbyButton.Style.PANEL, b -> onClose()));

		// the player, standing on the card
		UUID id = mine() ? minecraft.getUser().getProfileId() : PartyClient.uuidOf(name);
		var lobby = SkinLibrary.lobbySkin();
		var fallback = minecraft.getSkinManager().createLookup(minecraft.getGameProfile(), false);
		java.util.function.Supplier<PlayerSkin> skin = mine() ? lobby : () -> {
			SkinFetcher.Fetched f = id == null ? null : SkinFetcher.get(id);
			PlayerSkin shared = id == null ? null : PartyClient.skinOf(id);
			return shared != null ? shared : f != null ? f.skin() : fallback.get();
		};
		int mw = modelW(), mh = Math.max(50, cardH() - 46 - 52);
		model = LobbyAvatar.create(mw, mh, skin);
		if (model != null) {
			model.emote(() -> card().emote(), () -> { // finished emotes start again after a short pause
					Emotes.Emote e = Emotes.Emote.byId(card().emote());
					if (e == null || e.durationMs == 0) return openedAt;
					long cycle = e.durationMs + 1200, now = System.currentTimeMillis();
					return openedAt + ((now - openedAt) / cycle) * cycle;
				}).facing(20f).followMouse(mine())
				.glow(() -> mine() ? Progression.color(Progression.PADS, Progression.padId()) : 0)
				.place(cardX() + cardW() - mw - 6, 40 + 44, mw, mh);
			addRenderableWidget(model);
		}
		if (mine()) initMine(); else initTheirs();
	}

	private Profile.Card card() {
		return mine() ? PartyClient.myCard() : PartyClient.cardOf(name);
	}

	// ---------------------------------------------------------------- yours

	private void initMine() {
		int x = rightX(), w = rightW();
		int half = (w - 4) / 2;
		addRenderableWidget(new LobbyButton(x, 34, half, 14, Component.literal("LOOK"), LobbyButton.Style.TAB, b -> { aboutTab = false; rebuildWidgets(); }).selected(!aboutTab));
		addRenderableWidget(new LobbyButton(x + half + 4, 34, half, 14, Component.literal("ABOUT & PRIVACY"), LobbyButton.Style.TAB, b -> { aboutTab = true; rebuildWidgets(); }).selected(aboutTab));
		int y = 54;
		if (!aboutTab) {
			List<Progression.Title> titles = new ArrayList<>();
			for (Progression.Title t : Progression.TITLES) if (Progression.has(Progression.Kind.TITLE, t.id(), t.level())) titles.add(t);
			lockedCount += Progression.TITLES.length - titles.size();
			int ti = 0;
			for (int i = 0; i < titles.size(); i++) if (titles.get(i).id().equals(Progression.titleId())) ti = i;
			picker(x, y, w, "TITLE", titles.size(), ti, i -> Progression.chooseTitle(titles.get(i)), i -> titles.get(i).text());
			y += 18;
			pickerStyles(x, y, w, "BANNER", Progression.Kind.BANNER, Progression.BANNERS, Progression.bannerId(), Progression::chooseBanner);
			y += 18;
			pickerStyles(x, y, w, "FRAME", Progression.Kind.FRAME, Progression.FRAMES, Progression.frameId(), Progression::chooseFrame);
			y += 18;
			pickerStyles(x, y, w, "CARD EFFECT", Progression.Kind.EFFECT, Progression.EFFECTS, Progression.effectId(), Progression::chooseEffect);
			y += 18;
			pickerStyles(x, y, w, "NAME COLOUR", Progression.Kind.TAG, Progression.TAGS, Progression.tagId(), s -> Progression.choose(false, s));
			y += 18;
			pickerStyles(x, y, w, "GLOW PAD", Progression.Kind.PAD, Progression.PADS, Progression.padId(), s -> Progression.choose(true, s));
			y += 18;
			List<Emotes.Emote> emotes = new ArrayList<>();
			emotes.add(null);
			for (Emotes.Emote e : Emotes.Emote.values()) if (Emotes.unlocked(e)) emotes.add(e);
			int ei = 0;
			for (int i = 1; i < emotes.size(); i++) if (emotes.get(i).id.equals(Progression.favEmote())) ei = i;
			picker(x, y, w, "SHOWCASE", emotes.size(), ei, i -> Progression.chooseFavEmote(emotes.get(i) == null ? "" : emotes.get(i).id),
				i -> emotes.get(i) == null ? "No emote" : emotes.get(i).label);
		} else {
			bioBox = addRenderableWidget(new EditBox(font, x, y + 10, w - 50, 16, Component.literal("Bio")));
			bioBox.setMaxLength(60);
			bioBox.setHint(Component.literal("Write something about you..."));
			bioBox.setValue(Profile.bio());
			addRenderableWidget(new LobbyButton(x + w - 46, y + 10, 46, 16, Component.literal("SAVE"), LobbyButton.Style.ACTION, b -> {
				Profile.setBio(bioBox.getValue());
				PartyClient.profileChanged();
				status = "Bio saved";
			}).textScale(1f));
			y += 40;
			privacyY = y;
			toggle(x, y + 10, half, "shareServer", "Show my server");
			toggle(x + half + 4, y + 10, half, "shareTopServer", "Show most played");
			toggle(x, y + 28, half, "shareLevel", "Show my level");
			toggle(x + half + 4, y + 28, half, "shareOnline", "Show me online");
		}
		int by = height - 46;
		int third = (w - 8) / 3;
		addRenderableWidget(new LobbyButton(x, by, third, 16, Component.literal("SHOP"), LobbyButton.Style.ACTION,
			b -> minecraft.gui.setScreen(new ShopScreen(this))).textScale(1f));
		addRenderableWidget(new LobbyButton(x + third + 4, by, third, 16, Component.literal("PASS"), LobbyButton.Style.PANEL,
			b -> minecraft.gui.setScreen(new LevelScreen(this))));
		addRenderableWidget(new LobbyButton(x + 2 * (third + 4), by, third, 16, Component.literal("LOCKER"), LobbyButton.Style.PANEL,
			b -> minecraft.gui.setScreen(new LockerScreen(this))));
	}

	private void pickerStyles(int x, int y, int w, String label, Progression.Kind kind, Progression.Style[] all, String current, java.util.function.Consumer<Progression.Style> choose) {
		List<Progression.Style> open = new ArrayList<>();
		for (Progression.Style s : all) if (Progression.has(kind, s.id(), s.level())) open.add(s);
		int idx = 0;
		for (int i = 0; i < open.size(); i++) if (open.get(i).id().equals(current)) idx = i;
		picker(x, y, w, label, open.size(), idx, i -> choose.accept(open.get(i)), i -> open.get(i).name());
		lockedCount += all.length - open.size();
	}

	private int lockedCount;
	private int privacyY;

	private void picker(int x, int y, int w, String label, int count, int index, java.util.function.IntConsumer choose, java.util.function.IntFunction<String> name) {
		int lw = 70;
		int vw = w - lw - 40;
		addRenderableWidget(new LobbyButton(x + lw, y, 16, 16, Component.literal("<"), LobbyButton.Style.PANEL, b -> {
			if (count > 0) { choose.accept((index - 1 + count) % count); PartyClient.profileChanged(); rebuildWidgets(); }
		}));
		LobbyButton value = addRenderableWidget(new LobbyButton(x + lw + 18, y, vw, 16, Component.literal(count == 0 ? "-" : name.apply(index)), LobbyButton.Style.PANEL, b -> {
			if (count > 0) { choose.accept((index + 1) % count); PartyClient.profileChanged(); rebuildWidgets(); }
		}));
		value.setTooltip(Tooltip.create(Component.literal("Click or use the arrows to change your " + label.toLowerCase())));
		addRenderableWidget(new LobbyButton(x + lw + 20 + vw, y, 16, 16, Component.literal(">"), LobbyButton.Style.PANEL, b -> {
			if (count > 0) { choose.accept((index + 1) % count); PartyClient.profileChanged(); rebuildWidgets(); }
		}));
		labels.add(new Object[]{label, x, y + 4});
	}

	private final List<Object[]> labels = new ArrayList<>();

	private void toggle(int x, int y, int w, String key, String label) {
		boolean on = Profile.flag(key);
		addRenderableWidget(new LobbyButton(x, y, w, 16, Component.literal(label + ": " + (on ? "ON" : "OFF")), LobbyButton.Style.PANEL, b -> {
			Profile.toggle(key);
			PartyClient.profileChanged();
			rebuildWidgets();
		}).selected(on).textScale(1f));
	}

	// ---------------------------------------------------------------- theirs

	private void initTheirs() {
		int x = rightX(), w = rightW();
		Profile.Card card = PartyClient.cardOf(name);
		int bw = Math.min(150, w), y = 44;
		addRenderableWidget(new LobbyButton(x, y, bw, 18, Component.literal("MESSAGE"), LobbyButton.Style.ACTION,
			b -> minecraft.gui.setScreen(new ConversationScreen(this, name))).textScale(1f));
		y += 22;
		addRenderableWidget(new LobbyButton(x, y, bw, 18, Component.literal("INVITE TO SQUAD"), LobbyButton.Style.ACTION, b -> {
			PartyClient.invite(name);
			status = "Invite sent to " + name + (card.inGame() ? " (they get it in their game)" : "");
		}).textScale(1f)).active = card.online();
		y += 22;
		boolean canJoinGame = card.online() && card.inGame() && !card.server().isEmpty();
		if (canJoinGame) {
			addRenderableWidget(new LobbyButton(x, y, bw, 18, Component.literal("JOIN THEIR GAME"), LobbyButton.Style.ACTION, b -> joinGame(minecraft, this, card)).textScale(1f))
				.setTooltip(Tooltip.create(Component.literal(card.lan() ? "They're hosting a world: works if you're on the same Wi-Fi/network" : "Go to " + card.server())));
		} else if (card.canJoinSquad()) { // their squad is public: no need to ask
			addRenderableWidget(new LobbyButton(x, y, bw, 18, Component.literal("JOIN THEIR SQUAD"), LobbyButton.Style.ACTION, b -> {
				PartyClient.joinCode(card.squad());
				status = "Joining " + name + "'s squad...";
			}).textScale(1f)).setTooltip(Tooltip.create(Component.literal("Their squad is public (" + card.squadOpen() + " open)")));
		} else {
			LobbyButton ask = addRenderableWidget(new LobbyButton(x, y, bw, 18, Component.literal("ASK TO JOIN SQUAD"), LobbyButton.Style.PANEL, b -> {
				PartyClient.askToJoin(name);
				status = "Asked " + name + " - they get a pop-up with LET IN";
			}).textScale(1f));
			ask.active = card.online();
		}
		y += 30;
		boolean friend = Social.isFriend(name);
		addRenderableWidget(new LobbyButton(x, y, bw, 18, Component.literal(friend ? "REMOVE FRIEND" : "ADD FRIEND"), LobbyButton.Style.PANEL, b -> {
			if (friend) { Friends.remove(name); status = name + " removed from your Squadfall friends"; }
			else { LobbyScreen.sendFriendRequest(name); status = name + " added to your friends"; }
			rebuildWidgets();
		})).setTooltip(Tooltip.create(Component.literal(friend ? "Minecraft friends are removed in your launcher" : "Adds them to your friends list")));
		y += 22;
		boolean muted = Social.muted(name) && !Social.blocked(name);
		addRenderableWidget(new LobbyButton(x, y, bw, 18, Component.literal(muted ? "UNMUTE" : "MUTE"), LobbyButton.Style.PANEL, b -> {
			Social.setMuted(name, !muted);
			status = muted ? name + " unmuted" : name + " muted: no pop-ups, sounds or chat bubbles from them";
			rebuildWidgets();
		})).active = !Social.blocked(name);
		y += 22;
		if (dev.squadlobby.client.Admin.isMe()) { // admins: straight to the admin tools for this player
			addRenderableWidget(new LobbyButton(x + bw + 4, 44, Math.min(70, w - bw - 4), 18, Component.literal("ADMIN"), LobbyButton.Style.DANGER,
				b -> minecraft.gui.setScreen(new AdminPlayersScreen(this, name)))).setTooltip(Tooltip.create(Component.literal("Admin tools for " + name)));
		}
		boolean blocked = Social.blocked(name);
		addRenderableWidget(new LobbyButton(x, y, bw, 18, Component.literal(blocked ? "UNBLOCK" : "BLOCK"), LobbyButton.Style.DANGER, b -> {
			Social.setBlocked(name, !blocked);
			status = blocked ? name + " unblocked" : name + " blocked: their messages, invites and requests are ignored";
			rebuildWidgets();
		}));
	}

	/** Go where a friend is playing: hop servers from inside a game, or connect from the lobby. */
	static void joinGame(Minecraft mc, Screen parent, Profile.Card card) {
		if (card.server().isEmpty()) return;
		if (mc.level != null) dev.squadlobby.client.party.InGame.hopTo(card.server());
		else dev.squadlobby.client.modes.ServerModes.connectTo(parent, card.server(), card.server());
	}

	// ---------------------------------------------------------------- drawing

	@Override
	public void tick() {
		tickCount++;
		if (!mine() && tickCount % 40 == 0) rebuildWidgets(); // their status changes live
	}

	@Override
	public void onClose() {
		if (mine() && bioBox != null && !bioBox.getValue().strip().equals(Profile.bio())) Profile.setBio(bioBox.getValue());
		PartyClient.profileChanged();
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
		Theme.panel(g, rightX() - 6, 30, rightW() + 10, height - 30 - 34, false);
		// the card goes under the 3D model
		Profile.Card card = card();
		UUID id = mine() ? minecraft.getUser().getProfileId() : PartyClient.uuidOf(name);
		drawCard(g, font, cardX(), 40, cardW(), cardH(), card, id, modelW() + 4);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		Theme.bigText(g, font, mine() ? "MY PROFILE" : "PROFILE", 12, 10, 2f, Theme.TEXT);
		if (mine()) {
			g.centeredText(font, "This is what your friends see", cardX() + cardW() / 2, 43 + cardH(), Theme.TEXT_DIM);
			for (Object[] l : labels) g.text(font, (String) l[0], (int) l[1], (int) l[2], Theme.ACCENT, true);
			if (!aboutTab && lockedCount > 0) {
				String s = "+" + lockedCount + " more in the PASS and SHOP";
				g.text(font, Theme.trim(font, s, rightW()), rightX(), height - 58, 0xC0FFD54A, false);
			}
			if (aboutTab && bioBox != null) {
				g.text(font, "BIO", rightX(), bioBox.getY() - 9, Theme.ACCENT, true);
				g.text(font, "WHAT FRIENDS CAN SEE", rightX(), privacyY + 1, Theme.ACCENT, true);
			}
		} else {
			g.text(font, "ACTIONS", rightX(), 34, Theme.ACCENT, true);
		}
		String msg = !status.isEmpty() ? status : PartyClient.message();
		if (!msg.isEmpty()) g.centeredText(font, Theme.trim(font, msg, width - 100), width / 2 + 40, height - 20, Theme.ACTION);
	}

	/** The profile card itself (also the friends list preview). */
	public static void drawCard(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, Profile.Card c, UUID id) {
		drawCard(g, font, x, y, w, h, c, id, 0);
	}

	/** @param reserveRight space kept free on the right for a 3D model (0 = none). */
	public static void drawCard(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, Profile.Card c, UUID id, int reserveRight) {
		Theme.round(g, x, y, w, h, 8, 0xF0141020, 0xF00A0814);
		int bh = Math.min(44, h / 4 + 8);
		ProfileArt.banner(g, x, y, w, bh, c.banner());
		ProfileArt.effect(g, x + 2, y + 2, w - 4, h - 4, c.effect());
		// face + frame, overlapping the banner
		var skin = id == null ? null : SkinFetcher.get(id);
		int fs = 32, fx = x + 10, fy = y + bh - 18;
		Theme.round(g, fx - 2, fy - 2, fs + 4, fs + 4, 5, 0xFF0A0814, 0xFF0A0814);
		if (skin != null) {
			g.blit(RenderPipelines.GUI_TEXTURED, skin.texture(), fx, fy, 8f, 8f, fs, fs, 8, 8, 64, 64);
			g.blit(RenderPipelines.GUI_TEXTURED, skin.texture(), fx, fy, 40f, 8f, fs, fs, 8, 8, 64, 64);
		} else {
			Theme.round(g, fx, fy, fs, fs, 4, 0xFF3A3360, 0xFF241F40);
			Theme.bigCenteredText(g, font, c.name().substring(0, 1).toUpperCase(), fx + fs / 2, fy + 8, 2f, Theme.TEXT);
		}
		ProfileArt.frame(g, fx, fy, fs, c.frame());
		g.fill(fx + fs - 6, fy + fs - 6, fx + fs + 1, fy + fs + 1, 0xFF0A0814);
		g.fill(fx + fs - 5, fy + fs - 5, fx + fs, fy + fs, c.online() ? (c.inGame() ? 0xFFFFB347 : Theme.ACTION) : 0xFF666666);
		// level badge on the banner
		if (c.level() > 0) {
			String lv = "LV " + c.level();
			int lw = font.width(lv) + 8;
			Theme.round(g, x + w - lw - 6, y + 6, lw, 12, 4, 0xE0000000 | (Theme.ACCENT & 0xFFFFFF), Theme.shade(Theme.ACCENT, 0.7f));
			g.text(font, lv, x + w - lw - 2, y + 8, Theme.TEXT_DARK, false);
		}
		// name, title, badges
		int tagColor = Progression.color(Progression.TAGS, c.tag());
		if (tagColor == 0) tagColor = Theme.TEXT;
		int tx = fx + fs + 8, textW = w - (tx - x) - 8 - reserveRight;
		int ny = y + bh + 2;
		g.text(font, Theme.trim(font, c.name(), textW), tx, ny, tagColor, true);
		if (!c.title().isEmpty()) g.text(font, Theme.trim(font, c.title(), textW), tx, ny + 10, 0xFFFFD54A, false);
		int by = fy + fs + 8, bx = x + 10, colW = w - 20 - reserveRight;
		for (String b : c.badgeList()) {
			if (b.equals("admin") && !c.admin()) continue; // only the real admin gets that one
			Progression.Badge badge = Progression.badgeById(b);
			if (badge == null) continue;
			int bw = font.width(badge.text()) + 6;
			if (bx + bw > x + 10 + colW) { bx = x + 10; by += 12; if (by > y + h - 60) break; }
			ProfileArt.pill(g, font, badge.text(), bx, by, badge.color());
			bx += bw + 3;
		}
		if (c.admin() && !c.badgeList().contains("admin")) ProfileArt.pill(g, font, "ADMIN", bx, by, 0xFFFF4D6D);
		int ty = by + 14;
		// status and bio
		String st = !c.online() ? "Offline" : c.inGame() ? (c.server().isEmpty() ? "In game" : c.lan() ? "In a world (home network)" : "In game") : c.afk() ? "AFK" : c.where();
		g.text(font, Theme.trim(font, "● " + st, colW), x + 10, ty, c.online() ? (c.inGame() ? 0xFFFFB347 : Theme.ACTION) : 0xFF888888, false);
		ty += 12;
		if (!c.bio().isEmpty() && ty < y + h - 56) {
			var lines = font.split(Component.literal("\"" + c.bio() + "\""), colW);
			for (int i = 0; i < Math.min(2, lines.size()) && ty < y + h - 56; i++) { g.text(font, lines.get(i), x + 10, ty, 0xFFD8D4F0, false); ty += 10; }
		}
		// stats at the bottom
		int sy = y + h - 48;
		g.fill(x + 8, sy - 4, x + w - 8, sy - 3, 0x30FFFFFF);
		row(g, font, x, sy, w, "PLAYING NOW", c.online() && !c.server().isEmpty() ? (c.lan() ? "A world" : c.server()) : c.online() && c.inGame() ? "Hidden" : "-");
		row(g, font, x, sy + 11, w, "MOST PLAYED", c.mostPlayed().isEmpty() ? "Hidden / none yet" : c.mostPlayed());
		row(g, font, x, sy + 22, w, "PLAYTIME", (c.hours() < 0 ? "-" : c.hours() + " h") + (c.games() >= 0 ? "   GAMES  " + c.games() : ""));
		Emotes.Emote fav = Emotes.Emote.byId(c.emote());
		row(g, font, x, sy + 33, w, "SHOWCASE", fav == null ? "-" : fav.label);
	}

	private static void row(GuiGraphicsExtractor g, Font font, int x, int y, int w, String k, String v) {
		g.text(font, k, x + 10, y, Theme.TEXT_DIM, false);
		int vx = x + 10 + 72;
		g.text(font, Theme.trim(font, v, w - (vx - x) - 8), vx, y, Theme.TEXT, false);
	}
}
