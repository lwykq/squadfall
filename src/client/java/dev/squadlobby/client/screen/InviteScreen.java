package dev.squadlobby.client.screen;

import dev.squadlobby.client.party.PartyClient;
import dev.squadlobby.client.party.Social;
import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Everything for getting people into your squad, on one screen:
 *  left   - your squad code (copy it), join a friend's code, invite by name
 *  middle - your friends + recent squadmates, online ones first, one-click INVITE
 *  right  - add a Minecraft friend by name, accept incoming friend requests
 */
public class InviteScreen extends Screen {
	private static final int ROW_H = 22;

	private final Screen parent;
	private EditBox codeBox, nameBox, friendBox, serverBox, searchBox;
	private static String search = "";
	private final List<String> people = new ArrayList<>();          // friends + recent, display order
	private final Set<String> friendNames = new HashSet<>();
	private Set<String> online = new HashSet<>();
	private final List<PlayerSocialManager.PlayerData> requests = new ArrayList<>();
	private int page;
	private int tickCount;
	private int blockedY;
	private String statusSig = "";
	private boolean showServer;

	public InviteScreen(Screen parent) {
		super(Component.literal("Squad Up"));
		this.parent = parent;
	}

	// column geometry
	private int sideW() { return Math.max(104, (int) ((width - 40) * 0.25f)); }
	private int midW() { return width - 40 - 2 * sideW(); }
	private int colW() { return sideW(); }
	private int colW(int i) { return i == 1 ? midW() : sideW(); }
	private int col(int i) { return i == 0 ? 12 : i == 1 ? 12 + sideW() + 8 : 12 + sideW() + 8 + midW() + 8; }

	@Override
	protected void init() {
		loadPeople();
		int cw = colW();

		// ---- left: code + name ----
		int x = col(0);
		PartyClient.State s = PartyClient.state();
		String myCode = s.party() != null ? s.party().code() : "";
		addRenderableWidget(new LobbyButton(x + cw - 44, 50, 44, 16, Component.literal("COPY"), LobbyButton.Style.PANEL, b -> {
			if (!myCode.isEmpty()) {
				minecraft.keyboardHandler.setClipboard(myCode);
				PartyClient.say("Code " + myCode + " copied!");
			}
		})).active = !myCode.isEmpty();

		codeBox = addRenderableWidget(new EditBox(font, x, 92, cw - 48, 16, Component.literal("Squad code")));
		codeBox.setMaxLength(7);
		codeBox.setHint(Component.literal("e.g. K7Q2X"));
		addRenderableWidget(new LobbyButton(x + cw - 44, 92, 44, 16, Component.literal("JOIN"), LobbyButton.Style.ACTION, b -> {
			String c = codeBox.getValue().trim();
			if (!c.isEmpty()) { PartyClient.joinCode(c); codeBox.setValue(""); }
		}).textScale(1f));

		nameBox = addRenderableWidget(new EditBox(font, x, 132, cw - 48, 16, Component.literal("Player name")));
		nameBox.setMaxLength(16);
		nameBox.setHint(Component.literal("Player name"));
		addRenderableWidget(new LobbyButton(x + cw - 44, 132, 44, 16, Component.literal("INVITE"), LobbyButton.Style.ACTION, b -> {
			String n = nameBox.getValue().trim();
			if (!n.isEmpty()) { PartyClient.invite(n); nameBox.setValue(""); }
		}).textScale(1f));

		// ---- middle: friends + recent ----
		x = col(1);
		int mw = colW(1);
		searchBox = addRenderableWidget(new EditBox(font, x + 52, 37, mw - 52, 12, Component.literal("Search")));
		searchBox.setHint(Component.literal("Search friends"));
		searchBox.setValue(search);
		searchBox.setResponder(v -> { if (!v.equals(search)) { search = v; page = 0; rebuildWidgets(); setFocused(searchBox); searchBox.setFocused(true); } });
		int listTop = 54;
		int rows = Math.max(1, (height - listTop - 60) / ROW_H);
		int pages = Math.max(1, (people.size() + rows - 1) / rows);
		page = Math.min(page, pages - 1);
		for (int i = 0; i < rows; i++) {
			int idx = page * rows + i;
			if (idx >= people.size()) break;
			String name = people.get(idx);
			String where = PartyClient.presenceOf(name);
			boolean on = where != null || online.contains(name.toLowerCase(Locale.ROOT));
			int ry = listTop + i * ROW_H + 3;
			int bx = x + mw + 2; // buttons right-aligned: MSG  +  JOIN   (remove/mute/block are on their profile)
			dev.squadlobby.client.party.Profile.Card card = PartyClient.cardOf(name);
			boolean inSquad = where != null && where.startsWith("In a squad");
			boolean inGame = card.online() && card.inGame() && !card.server().isEmpty();
			LobbyButton join;
			if (inGame) { // they're playing: one click takes you straight to their game
				join = addRenderableWidget(new LobbyButton(bx - 30, ry, 30, 16, Component.literal("JOIN"), LobbyButton.Style.ACTION,
					b -> ProfileScreen.joinGame(minecraft, this, card)).textScale(1f));
				join.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(card.lan()
					? name + " is hosting a world: joining works on the same Wi-Fi/network"
					: "Go to " + card.server() + " where " + name + " is playing")));
			} else if (card.canJoinSquad()) { // a public squad with room: just join
				join = addRenderableWidget(new LobbyButton(bx - 30, ry, 30, 16, Component.literal("JOIN"), LobbyButton.Style.ACTION,
					b -> PartyClient.joinCode(card.squad())).textScale(1f));
				join.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Join " + name + "'s public squad (" + card.squadOpen() + " spot" + (card.squadOpen() == 1 ? "" : "s") + " open)")));
			} else {
				join = addRenderableWidget(new LobbyButton(bx - 30, ry, 30, 16, Component.literal("ASK"), LobbyButton.Style.PANEL,
					b -> PartyClient.askToJoin(name)));
				join.active = card.online() && !Social.blocked(name);
				join.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(card.online() ? "Ask to join " + name + "'s squad: they get a pop-up with LET IN"
					: name + " is offline")));
			}
			// click their face/name for their profile card
			addRenderableWidget(new LobbyButton(x - 2, ry - 2, Math.max(20, bx - 30 - 18 - 30 - x - 2), ROW_H - 2, Component.empty(), LobbyButton.Style.TAB,
				b -> minecraft.gui.setScreen(new ProfileScreen(this, name))))
				.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("View " + name + "'s profile (mute, block, more)")));
			LobbyButton inv = addRenderableWidget(new LobbyButton(bx - 30 - 18, ry, 16, 16,
				Component.literal("+"), on ? LobbyButton.Style.ACTION : LobbyButton.Style.PANEL, b -> PartyClient.invite(name)));
			inv.active = on;
			inv.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(on ? "Invite " + name + " to your squad" + (card.inGame() ? " (they get it in their game)" : "") : name + " is offline")));
			int unreadN = PartyClient.unread(name);
			addRenderableWidget(new LobbyButton(bx - 30 - 18 - 30, ry, 28, 16, Component.literal(unreadN > 0 ? "MSG" + unreadN : "MSG"),
				unreadN > 0 ? LobbyButton.Style.DANGER : LobbyButton.Style.PANEL, b -> minecraft.gui.setScreen(new ConversationScreen(this, name))))
				.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Message " + name + (on ? "" : " (they'll get it when they're on)"))));
		}
		if (pages > 1) {
			int py = listTop + rows * ROW_H + 2;
			LobbyButton prev = addRenderableWidget(new LobbyButton(x, py, 22, 14, Component.literal("<"), LobbyButton.Style.PANEL, b -> { page--; rebuildWidgets(); }));
			LobbyButton next = addRenderableWidget(new LobbyButton(x + 26, py, 22, 14, Component.literal(">"), LobbyButton.Style.PANEL, b -> { page++; rebuildWidgets(); }));
			prev.active = page > 0;
			next.active = page < pages - 1;
		}

		// ---- right: add friend + requests ----
		x = col(2);
		friendBox = addRenderableWidget(new EditBox(font, x, 50, cw - 48, 16, Component.literal("Friend name")));
		friendBox.setMaxLength(16);
		friendBox.setHint(Component.literal("Player name"));
		addRenderableWidget(new LobbyButton(x + cw - 44, 50, 44, 16, Component.literal("ADD"), LobbyButton.Style.ACTION, b -> {
			String n = friendBox.getValue().trim();
			if (!n.isEmpty()) { LobbyScreen.sendFriendRequest(n); friendBox.setValue(""); }
		}).textScale(1f));
		int ry = 92;
		for (int i = 0; i < Math.min(4, requests.size()); i++) {
			PlayerSocialManager.PlayerData req = requests.get(i);
			int y = ry + i * ROW_H;
			addRenderableWidget(new LobbyButton(x + cw - 62, y + 1, 36, 16, Component.literal("YES"), LobbyButton.Style.ACTION, b -> respond(req.id(), true)).textScale(1f));
			addRenderableWidget(new LobbyButton(x + cw - 24, y + 1, 24, 16, Component.literal("NO"), LobbyButton.Style.PANEL, b -> respond(req.id(), false)));
		}
		blockedY = ry + Math.max(1, Math.min(4, requests.size())) * ROW_H + 14;
		List<String> blocked = dev.squadlobby.client.party.Social.blockedList();
		for (int i = 0; i < Math.min(3, blocked.size()); i++) {
			String b0 = blocked.get(i);
			int y = blockedY + 10 + i * 18;
			if (y + 16 > height - 40) break;
			addRenderableWidget(new LobbyButton(x + cw - 56, y, 56, 15, Component.literal("UNBLOCK"), LobbyButton.Style.PANEL, b -> {
				dev.squadlobby.client.party.Social.setBlocked(b0, false);
				rebuildWidgets();
			}).textScale(1f));
		}

		// ---- bottom ----
		addRenderableWidget(new LobbyButton(12, height - 28, 70, 18, Component.literal("< BACK"), LobbyButton.Style.PANEL, b -> onClose()));
		addRenderableWidget(new LobbyButton(86, height - 28, 80, 18, Component.literal("MY PROFILE"), LobbyButton.Style.ACTION,
			b -> minecraft.gui.setScreen(new ProfileScreen(this, null))).textScale(1f));
		refreshOnline();
	}

	private void loadPeople() {
		people.clear();
		friendNames.clear();
		requests.clear();
		Map<String, String> ordered = new LinkedHashMap<>();
		try {
			PlayerSocialManager social = minecraft.getPlayerSocialManager();
			for (PlayerSocialManager.PlayerData f : social.getFriends()) {
				ordered.put(f.name().toLowerCase(Locale.ROOT), f.name());
				PartyClient.rememberPlayer(f.name(), f.id());
				friendNames.add(f.name().toLowerCase(Locale.ROOT));
			}
			requests.addAll(social.getIncomingRequests());
		} catch (Throwable ignored) {
			// friends unavailable (offline account)
		}
		for (String r : dev.squadlobby.client.party.Friends.all()) ordered.putIfAbsent(r.toLowerCase(Locale.ROOT), r);
		for (String r : PartyClient.recentPlayers()) ordered.putIfAbsent(r.toLowerCase(Locale.ROOT), r);
		ordered.remove(minecraft.getUser().getName().toLowerCase(Locale.ROOT));
		for (String r : PartyClient.conversationPartners()) ordered.putIfAbsent(r.toLowerCase(Locale.ROOT), r);
		for (String r : ordered.values()) PartyClient.watch(r);
		people.addAll(ordered.values());
		people.removeIf(dev.squadlobby.client.party.Social::blocked);
		if (!search.isBlank()) people.removeIf(n -> !n.toLowerCase(Locale.ROOT).contains(search.strip().toLowerCase(Locale.ROOT)));
		// online first, then alphabetical
		people.sort((a, b) -> {
			int ua = PartyClient.unread(a), ub = PartyClient.unread(b); // unread messages first
			if ((ua > 0) != (ub > 0)) return ua > 0 ? -1 : 1;
			boolean oa = online.contains(a.toLowerCase(Locale.ROOT)), ob = online.contains(b.toLowerCase(Locale.ROOT));
			if (oa != ob) return oa ? -1 : 1;
			return a.compareToIgnoreCase(b);
		});
	}

	private void refreshOnline() {
		PartyClient.checkOnline(new ArrayList<>(people), result -> {
			if (!result.equals(online)) {
				online = result;
				if (minecraft.gui.screen() == this) rebuildWidgets();
			}
		});
	}

	private void respond(UUID id, boolean accept) {
		try {
			var social = minecraft.getPlayerSocialManager();
			(accept ? social.acceptIncomingFriendRequest(id) : social.declineIncomingFriendRequest(id))
				.whenComplete((r, e) -> minecraft.execute(() -> {
					PartyClient.say(e != null ? "Something went wrong" : accept ? "Friend added!" : "Request declined");
					rebuildWidgets();
				}));
		} catch (Throwable t) {
			PartyClient.say("Friends need a signed-in Microsoft account");
		}
	}

	@Override
	public void tick() {
		tickCount++;
		if (tickCount % 60 == 0) refreshOnline();
		if (tickCount % 20 == 0) { // someone started/stopped playing: swap their JOIN / ASK button
			StringBuilder sig = new StringBuilder();
			for (String p : people) { var c = PartyClient.cardOf(p); sig.append(c.online()).append(c.inGame()).append(c.server()).append(c.canJoinSquad()).append(PartyClient.presenceOf(p)).append(PartyClient.unread(p)); }
			if (!sig.toString().equals(statusSig)) { boolean first = statusSig.isEmpty(); statusSig = sig.toString(); if (!first) rebuildWidgets(); }
		}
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
		int cw = colW();
		for (int i = 0; i < 3; i++) Theme.panel(g, col(i) - 4, 34, colW(i) + 8, height - 34 - 34, false);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		int cw = colW();
		Theme.bigText(g, font, "SQUAD UP", 12, 10, 2f, Theme.TEXT);
		PartyClient.State s = PartyClient.state();
		if (s.party() != null) {
			String info = LobbyScreen.sizeName(s.party().maxSize()) + "  " + s.party().members().size() + "/" + s.party().maxSize();
			g.text(font, info, 12 + font.width("SQUAD UP") * 2 + 12, 16, Theme.TEXT_DIM, false);
		}

		// left
		int x = col(0);
		g.text(font, "YOUR SQUAD CODE", x, 40, Theme.ACCENT, true);
		String code = s.party() != null && !s.party().code().isEmpty() ? s.party().code() : "-----";
		Theme.bigText(g, font, code, x, 51, 1.5f, Theme.TEXT);
		g.text(font, "JOIN A FRIEND'S CODE", x, 82, Theme.ACCENT, true);
		g.text(font, "INVITE BY NAME", x, 122, Theme.ACCENT, true);
		g.textWithWordWrap(font, Component.literal("Share your code so friends can jump straight into your squad."),
			x, 156, cw, Theme.TEXT_DIM, false);

		// middle
		x = col(1);
		g.text(font, "FRIENDS", x, 40, Theme.ACCENT, true);
		int listTop = 50;
		int rows = Math.max(1, (height - listTop - 60) / ROW_H);
		if (people.isEmpty()) {
			g.textWithWordWrap(font, Component.literal("No friends yet. Add some on the right, or share your squad code."),
				x, listTop + 4, cw, Theme.TEXT_DIM, false);
		}
		int mw = colW(1);
		for (int i = 0; i < rows; i++) {
			int idx = page * rows + i;
			if (idx >= people.size()) break;
			String name = people.get(idx);
			int y = listTop + i * ROW_H;
			String where = PartyClient.presenceOf(name);
			boolean on = where != null || online.contains(name.toLowerCase(Locale.ROOT));
			Theme.round(g, x - 2, y + 1, mw + 4, ROW_H - 2, 4, 0x30000000, 0x30000000);
			java.util.UUID id = PartyClient.uuidOf(name);
			var skin = id == null ? null : dev.squadlobby.client.skins.SkinFetcher.get(id);
			if (skin != null) { // face from their real skin
				g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, skin.texture(), x + 2, y + 3, 8f, 8f, 16, 16, 8, 8, 64, 64);
				g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, skin.texture(), x + 2, y + 3, 40f, 8f, 16, 16, 8, 8, 64, 64);
			} else {
				Theme.round(g, x + 2, y + 3, 16, 16, 3, 0xFF3A3360, 0xFF241F40);
				g.centeredText(font, name.substring(0, 1).toUpperCase(Locale.ROOT), x + 10, y + 7, Theme.TEXT);
			}
			g.fill(x + 15, y + 16, x + 19, y + 20, on ? Theme.ACTION : 0xFF666666);
			int textW = mw - 22 - 80;
			g.text(font, Theme.trim(font, name, textW), x + 22, y + 3, on ? Theme.TEXT : Theme.TEXT_DIM, false);
			if (PartyClient.unread(name) > 0) g.fill(x + 16, y + 2, x + 20, y + 6, Theme.DANGER);
			String sub = where != null ? where : on ? "Online" : friendNames.contains(name.toLowerCase(Locale.ROOT)) ? "Friend - offline" : "Offline";
			g.text(font, Theme.trim(font, sub, textW), x + 22, y + 12, on ? Theme.ACTION : 0xFF77729E, false);
		}

		// right
		x = col(2);
		g.text(font, "ADD A FRIEND", x, 40, Theme.ACCENT, true);
		g.text(font, "FRIEND REQUESTS", x, 82, Theme.ACCENT, true);
		if (requests.isEmpty()) g.text(font, "None right now", x, 96, Theme.TEXT_DIM, false);
		List<String> blockedNames = dev.squadlobby.client.party.Social.blockedList();
		if (!blockedNames.isEmpty() && blockedY + 8 < height - 40) {
			g.text(font, "BLOCKED", x, blockedY, Theme.DANGER, true);
			for (int i = 0; i < Math.min(3, blockedNames.size()); i++) {
				int yy = blockedY + 10 + i * 18;
				if (yy + 16 > height - 40) break;
				g.text(font, Theme.trim(font, blockedNames.get(i), cw - 62), x, yy + 4, Theme.TEXT_DIM, false);
			}
		}
		for (int i = 0; i < Math.min(4, requests.size()); i++) {
			g.text(font, Theme.trim(font, requests.get(i).name(), cw - 70), x, 92 + i * ROW_H + 5, Theme.TEXT, false);
		}

		String msg = PartyClient.message();
		if (!msg.isEmpty()) {
			int tw = font.width(msg) + 12;
			g.fill(width / 2 - tw / 2, height - 46, width / 2 + tw / 2, height - 34, 0xC0000000);
			g.centeredText(font, msg, width / 2, height - 44, Theme.TEXT);
		}
		if (PartyClient.status() == PartyClient.Status.OFFLINE) {
			g.text(font, "Squads offline (no internet?)", 90, height - 23, Theme.DANGER, false);
		}
	}
}
