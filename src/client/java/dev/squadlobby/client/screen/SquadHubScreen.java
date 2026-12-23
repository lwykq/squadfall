package dev.squadlobby.client.screen;

import dev.squadlobby.client.Admin;
import dev.squadlobby.client.Progression;
import dev.squadlobby.client.modes.ServerModes;
import dev.squadlobby.client.party.InGame;
import dev.squadlobby.client.party.PartyClient;
import dev.squadlobby.client.party.Social;
import dev.squadlobby.client.skins.SkinFetcher;
import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.Notify;
import dev.squadlobby.client.ui.ProfileArt;
import dev.squadlobby.client.ui.SquadHud;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.UUID;

/**
 * The Squadfall menu while you play (pause menu > SQUADFALL), all buttons, no keybinds:
 *  SQUAD    - who's in your squad and where they are (JOIN / MSG), invites, squad chat with SEND
 *  PLAY     - the squad's mode, PICK MODE, READY UP from inside your game (you all drop in together)
 *  ALERTS   - every notification, each with its button (REPLY, JOIN, LET IN, ...)
 *  SETTINGS - pop-ups or chat, do not disturb, the squad HUD, what reaches you in game
 */
public class SquadHubScreen extends Screen {
	public enum Tab { SQUAD, PLAY, ALERTS, SETTINGS }

	private static final int KEY_ENTER = 257, KEY_NUMPAD_ENTER = 335;
	private static Tab tab = Tab.SQUAD;
	private static String draft = "";
	private final Screen parent;
	private EditBox chatBox;
	private int tickCount;
	private String sig = "";
	private int alertPage;
	private LobbyButton levelButton;

	public SquadHubScreen(Screen parent) {
		super(Component.literal("Squadfall"));
		this.parent = parent;
	}

	public SquadHubScreen(Screen parent, Tab open) {
		this(parent);
		tab = open;
	}

	private int top() { return 50; }
	private int bottom() { return height - 32; }

	@Override
	protected void init() {
		sig = signature();
		if (tab == Tab.ALERTS) Notify.markAllRead();
		// header: level bar (opens the pass)
		levelButton = addRenderableWidget(new LobbyButton(width - 12 - 124, 6, 124, 24, Component.empty(), LobbyButton.Style.TAB,
			b -> minecraft.gui.setScreen(new LevelScreen(this))));
		levelButton.setTooltip(Tooltip.create(Component.literal("Squadfall Pass: " + Progression.xpIntoLevel() + "/" + Progression.XP_PER_LEVEL + " XP to the next level")));

		// tabs
		int x = 12;
		int alerts = Notify.unread();
		x += tabButton(x, "SQUAD", Tab.SQUAD);
		x += tabButton(x, "PLAY", Tab.PLAY);
		x += tabButton(x, alerts > 0 ? "ALERTS (" + alerts + ")" : "ALERTS", Tab.ALERTS);
		x += tabButton(x, "SETTINGS", Tab.SETTINGS);
		// quick links on the right
		int unread = PartyClient.totalUnread();
		int rx = width - 12;
		rx -= link(rx, "SHOP", () -> new ShopScreen(this));
		rx -= link(rx, "PROFILE", () -> new ProfileScreen(this, null));
		rx -= link(rx, unread > 0 ? "FRIENDS (" + unread + ")" : "FRIENDS", () -> new InviteScreen(this));
		if (Admin.isMe() && rx - 40 > x) link(rx, "ADMIN", () -> new AdminScreen(this));

		switch (tab) {
			case SQUAD -> initSquad();
			case PLAY -> initPlay();
			case ALERTS -> initAlerts();
			case SETTINGS -> initSettings();
		}

		addRenderableWidget(new LobbyButton(12, height - 26, 70, 18, Component.literal("< BACK"), LobbyButton.Style.PANEL, b -> onClose()));
		if (minecraft.level != null) addRenderableWidget(new LobbyButton(width - 12 - 110, height - 26, 110, 18, Component.literal("BACK TO GAME"), LobbyButton.Style.ACTION,
			b -> minecraft.gui.setScreen(null)).textScale(1f));
	}

	private int tabButton(int x, String label, Tab t) {
		int w = font.width(label) + 12;
		addRenderableWidget(new LobbyButton(x, 32, w, 14, Component.literal(label), LobbyButton.Style.TAB, b -> { tab = t; alertPage = 0; rebuildWidgets(); })
			.selected(tab == t));
		return w + 2;
	}

	private int link(int right, String label, java.util.function.Supplier<Screen> open) {
		int w = font.width(label) + 10;
		LobbyButton.Style style = label.startsWith("ADMIN") ? LobbyButton.Style.DANGER : label.contains("(") ? LobbyButton.Style.ACTION : LobbyButton.Style.PANEL;
		addRenderableWidget(new LobbyButton(right - w, 32, w, 14, Component.literal(label), style, b -> minecraft.gui.setScreen(open.get())).textScale(1f));
		return w + 3;
	}

	// ---------------------------------------------------------------- SQUAD

	private int colW() { return (width - 32) / 2; }

	private void initSquad() {
		PartyClient.State s = PartyClient.state();
		int cw = colW(), x = 12, y = top() + 12;
		String here = PartyClient.currentServer();
		if (s.party() != null) {
			for (PartyClient.Member m : s.others()) {
				if (y > bottom() - 70) break;
				String srv = PartyClient.serverOf(m.uuid());
				int bx = x + cw - 4;
				if (!srv.isEmpty() && !srv.equalsIgnoreCase(here)) {
					bx -= 38;
					addRenderableWidget(new LobbyButton(bx, y + 1, 36, 14, Component.literal("JOIN"), LobbyButton.Style.ACTION, b -> joinServer(srv)).textScale(1f))
						.setTooltip(Tooltip.create(Component.literal("Go to " + srv + " with " + m.name())));
				}
				bx -= 32;
				addRenderableWidget(new LobbyButton(bx, y + 1, 30, 14, Component.literal("MSG"), LobbyButton.Style.PANEL, b -> minecraft.gui.setScreen(new ConversationScreen(this, m.name()))));
				bx -= 18;
				addRenderableWidget(new LobbyButton(bx, y + 1, 16, 14, Component.literal("i"), LobbyButton.Style.PANEL, b -> minecraft.gui.setScreen(new ProfileScreen(this, m.name()))))
					.setTooltip(Tooltip.create(Component.literal(m.name() + "'s profile")));
				if (s.isLeader()) {
					bx -= 16;
					addRenderableWidget(new LobbyButton(bx, y + 1, 14, 14, Component.literal("x"), LobbyButton.Style.DANGER, b -> PartyClient.kick(m.uuid())))
						.setTooltip(Tooltip.create(Component.literal("Remove " + m.name() + " from the squad")));
				}
				y += 20;
			}
		}
		if (s.party() != null && s.party().maxSize() > 1) { // public squad: friends join with one click
			boolean pub = s.party().open();
			LobbyButton p = addRenderableWidget(new LobbyButton(x + cw - 76, top() + 1, 76, 11, Component.literal(pub ? "PUBLIC: ON" : "PUBLIC: OFF"), LobbyButton.Style.PANEL,
				b -> PartyClient.setPublic(!pub)).selected(pub).textScale(1f));
			p.active = s.isLeader();
			p.setTooltip(Tooltip.create(Component.literal(s.isLeader() ? "Public = friends can join without an invite" : "The leader decides if the squad is public")));
		}
		int by = bottom() - 40;
		int half = (cw - 4) / 2;
		addRenderableWidget(new LobbyButton(x, by + 20, half, 16, Component.literal("INVITE FRIENDS"), LobbyButton.Style.ACTION,
			b -> minecraft.gui.setScreen(new InviteScreen(this))).textScale(1f));
		if (s.inSquad()) addRenderableWidget(new LobbyButton(x + half + 4, by + 20, half, 16, Component.literal("LEAVE SQUAD"), LobbyButton.Style.DANGER, b -> PartyClient.leave()));
		// an invite or join request waiting for you
		if (!s.invites().isEmpty()) {
			PartyClient.Invite inv = s.invites().getFirst();
			addRenderableWidget(new LobbyButton(x, by, half, 16, Component.literal("JOIN " + inv.from()), LobbyButton.Style.ACTION, b -> PartyClient.accept(inv.partyId())).textScale(1f));
			addRenderableWidget(new LobbyButton(x + half + 4, by, half, 16, Component.literal("NO THANKS"), LobbyButton.Style.PANEL, b -> PartyClient.decline(inv.partyId())));
		} else {
			List<String> reqs = PartyClient.joinRequests();
			if (!reqs.isEmpty()) {
				String who = reqs.getFirst();
				addRenderableWidget(new LobbyButton(x, by, half, 16, Component.literal("LET " + who + " IN"), LobbyButton.Style.ACTION, b -> PartyClient.answerJoinRequest(who, true)).textScale(1f));
				addRenderableWidget(new LobbyButton(x + half + 4, by, half, 16, Component.literal("NO"), LobbyButton.Style.PANEL, b -> PartyClient.answerJoinRequest(who, false)));
			}
		}

		// chat
		x = 20 + cw;
		chatBox = addRenderableWidget(new EditBox(font, x, bottom() - 20, cw - 46, 16, Component.literal("Chat")));
		chatBox.setMaxLength(120);
		chatBox.setHint(Component.literal(s.inSquad() ? "Squad chat (@name = private)" : "@name message"));
		chatBox.setValue(draft);
		chatBox.setResponder(v -> draft = v);
		addRenderableWidget(new LobbyButton(x + cw - 42, bottom() - 20, 42, 16, Component.literal("SEND"), LobbyButton.Style.ACTION, b -> send()).textScale(1f));
	}

	private void joinServer(String srv) {
		if (minecraft.level != null) InGame.hopTo(srv);
		else ServerModes.connectTo(this, srv, srv);
	}

	private void send() {
		String text = chatBox.getValue().strip();
		if (text.isEmpty()) return;
		if (text.startsWith("@")) {
			String[] p = text.substring(1).split(" ", 2);
			if (p.length < 2 || p[1].isBlank()) { PartyClient.say("Type @name then your message"); return; }
			PartyClient.dm(p[0], p[1]);
		} else {
			PartyClient.chat(text);
			if (!PartyClient.state().inSquad()) PartyClient.note("Nobody in your squad yet - type @name message to message a friend");
		}
		chatBox.setValue("");
		draft = "";
	}

	// ---------------------------------------------------------------- PLAY (ready up from in game)

	private void initPlay() {
		PartyClient.State s = PartyClient.state();
		int x = 12, w = Math.min(220, width / 2 - 20), y = top() + 14;
		boolean squad = s.inSquad();
		LobbyButton pick = addRenderableWidget(new LobbyButton(x, y + 48, w, 18, Component.literal(squad && !s.canLead() ? "LEADER PICKS THE MODE" : "PICK MODE"),
			LobbyButton.Style.PANEL, b -> minecraft.gui.setScreen(new ModeSelectScreen(this))).textScale(1f));
		pick.active = !squad || s.canLead();
		String ip = squad ? s.party().modeIp() : ServerModes.selectedIp();
		long countdown = PartyClient.countdownMillis();
		if (squad) {
			boolean ready = s.meReady();
			String label = countdown >= 0 ? "DROPPING IN " + (countdown / 1000 + 1) + "..." : ready ? "UNREADY  (" + s.readyCount() + "/" + s.party().members().size() + ")"
				: "READY UP  (" + s.readyCount() + "/" + s.party().members().size() + ")";
			LobbyButton r = addRenderableWidget(new LobbyButton(x, y + 72, w, 30, Component.literal(label), ready ? LobbyButton.Style.DANGER : LobbyButton.Style.ACTION, b -> {
				if (!s.meReady() && ServerModes.isWorld(ip)) Progression.event("world", 1);
				PartyClient.setReady(!s.meReady());
			}).textScale(1.3f));
			r.active = !ip.isEmpty() && countdown < 0;
			if (ip.isEmpty()) r.setTooltip(Tooltip.create(Component.literal(s.canLead() ? "Pick a mode first" : "Waiting for your leader to pick a mode")));
		} else {
			LobbyButton go = addRenderableWidget(new LobbyButton(x, y + 72, w, 30, Component.literal("PLAY NOW"), LobbyButton.Style.ACTION, b -> playSolo()).textScale(1.3f));
			go.active = ServerModes.hasSelection() && !ServerModes.selectedIp().equalsIgnoreCase(PartyClient.currentServer());
			go.setTooltip(Tooltip.create(Component.literal(go.active ? "Leave this game and go there now" : ServerModes.hasSelection() ? "You're already there" : "Pick a mode first")));
		}
		recentButtons(s, w);
		// everyone's somewhere else: follow them
		if (squad) {
			String target = "";
			for (PartyClient.Member m : s.others()) { String srv = PartyClient.serverOf(m.uuid()); if (!srv.isEmpty() && !srv.equalsIgnoreCase(PartyClient.currentServer())) { target = srv; break; } }
			if (!target.isEmpty()) {
				String t = target;
				addRenderableWidget(new LobbyButton(x, y + 108, w, 16, Component.literal("GO TO MY SQUAD'S SERVER"), LobbyButton.Style.PANEL, b -> joinServer(t)).textScale(1f))
					.setTooltip(Tooltip.create(Component.literal("Join them on " + t)));
			}
		}
	}

	/** Where the RECENT GAMES list starts on the PLAY tab (under the ready check in a squad). */
	private int recentTop(PartyClient.State s) {
		int ry = top() + 30;
		if (s.inSquad()) ry += s.party().members().size() * 16 + 46;
		return ry;
	}

	private static boolean pickable(Progression.Played p) {
		return ServerModes.isWorld(p.where()) || ServerModes.byIp(p.where()) != null;
	}

	private void recentButtons(PartyClient.State s, int w) {
		boolean can = !s.inSquad() || s.canLead();
		int rx = w + 34, rw = width - w - 52, ry = recentTop(s);
		for (Progression.Played p : Progression.recentGames()) {
			if (ry + 14 > bottom() - 2) break;
			if (can && pickable(p)) {
				addRenderableWidget(new LobbyButton(rx + rw - 32, ry, 32, 13, Component.literal("PICK"), LobbyButton.Style.PANEL, b -> {
					dev.squadlobby.client.LobbyConfig.set("selectedServer", p.where());
					dev.squadlobby.client.LobbyConfig.set("selectedServerName", p.name());
					PartyClient.say("Next game: " + p.name());
					rebuildWidgets();
				}).textScale(1f)).setTooltip(Tooltip.create(Component.literal("Play " + p.name() + " next")));
			}
			ry += 16;
		}
	}

	private void playSolo() {
		String ip = ServerModes.selectedIp();
		if (ip.isEmpty()) return;
		if (minecraft.level == null) { ServerModes.launch(this, ip, ServerModes.selectedName()); return; }
		if (ServerModes.isWorld(ip)) {
			minecraft.disconnectFromWorld(Component.literal("Switching worlds"));
			ServerModes.openWorld(ip.substring("world:".length()), new LobbyScreen());
		} else {
			InGame.hopTo(ip);
		}
	}

	// ---------------------------------------------------------------- ALERTS

	private int alertRowH() { return 26; }
	private int alertRows() { return Math.max(1, (bottom() - top() - 24) / alertRowH()); }

	private void initAlerts() {
		List<Notify.Alert> all = Notify.all();
		int rows = alertRows();
		int pages = Math.max(1, (all.size() + rows - 1) / rows);
		alertPage = Math.min(alertPage, pages - 1);
		int y = top() + 4, w = width - 24;
		for (int i = 0; i < rows; i++) {
			int idx = alertPage * rows + i;
			if (idx >= all.size()) break;
			Notify.Alert a = all.get(idx);
			int bx = 12 + w - 4;
			bx = actions(a, bx, y + 5);
			addRenderableWidget(new LobbyButton(12 + w - 18, y + 5, 14, 14, Component.literal("x"), LobbyButton.Style.PANEL, b -> { Notify.remove(a); rebuildWidgets(); }))
				.setTooltip(Tooltip.create(Component.literal("Dismiss")));
			y += alertRowH();
		}
		int by = bottom() - 16;
		if (!all.isEmpty()) addRenderableWidget(new LobbyButton(12, by, 70, 16, Component.literal("CLEAR ALL"), LobbyButton.Style.PANEL, b -> { Notify.clear(); rebuildWidgets(); }));
		if (pages > 1) {
			LobbyButton prev = addRenderableWidget(new LobbyButton(width - 12 - 52, by, 24, 16, Component.literal("<"), LobbyButton.Style.PANEL, b -> { alertPage--; rebuildWidgets(); }));
			LobbyButton next = addRenderableWidget(new LobbyButton(width - 12 - 24, by, 24, 16, Component.literal(">"), LobbyButton.Style.PANEL, b -> { alertPage++; rebuildWidgets(); }));
			prev.active = alertPage > 0;
			next.active = alertPage < pages - 1;
		}
	}

	/** The buttons for one alert, right to left from `right`. Returns where they end. */
	private int actions(Notify.Alert a, int right, int y) {
		right -= 18;
		String who = a.who();
		switch (a.kind()) {
			case MESSAGE -> right = action(right, y, "REPLY", LobbyButton.Style.ACTION, () -> minecraft.gui.setScreen(new ConversationScreen(this, who)));
			case INVITE -> {
				String[] d = a.data().split("\\|", -1);
				String code = d.length > 0 ? d[0] : "", srv = d.length > 1 ? d[1] : "";
				boolean pending = false;
				for (PartyClient.Invite i : PartyClient.state().invites()) if (i.partyId().equals(code)) pending = true;
				if (!srv.isEmpty() && !srv.equalsIgnoreCase(PartyClient.currentServer()))
					right = action(right, y, "JOIN + GO", LobbyButton.Style.ACTION, () -> { PartyClient.joinCode(code); joinServer(srv); });
				right = action(right, y, "JOIN", pending ? LobbyButton.Style.ACTION : LobbyButton.Style.PANEL, () -> { PartyClient.joinCode(code); Notify.remove(a); rebuildWidgets(); });
			}
			case REQUEST -> right = action(right, y, "LET IN", LobbyButton.Style.ACTION, () -> { PartyClient.answerJoinRequest(who, true); Notify.remove(a); rebuildWidgets(); });
			case FRIEND -> {
				var card = PartyClient.cardOf(who);
				if (card.online() && card.inGame() && !card.server().isEmpty() && !card.server().equalsIgnoreCase(PartyClient.currentServer()))
					right = action(right, y, "JOIN GAME", LobbyButton.Style.ACTION, () -> joinServer(card.server()));
				right = action(right, y, "INVITE", LobbyButton.Style.PANEL, () -> { PartyClient.invite(who); });
			}
			case READY -> right = action(right, y, "OPEN PLAY", LobbyButton.Style.ACTION, () -> { tab = Tab.PLAY; rebuildWidgets(); });
			case SQUAD -> { if (!who.isEmpty()) right = action(right, y, "PROFILE", LobbyButton.Style.PANEL, () -> minecraft.gui.setScreen(new ProfileScreen(this, who))); }
			case LEVEL, REWARD -> right = action(right, y, "PASS", LobbyButton.Style.PANEL, () -> minecraft.gui.setScreen(new LevelScreen(this)));
			case SHOP -> right = action(right, y, "SHOP", LobbyButton.Style.PANEL, () -> minecraft.gui.setScreen(new ShopScreen(this)));
			default -> {}
		}
		return right;
	}

	private int action(int right, int y, String label, LobbyButton.Style style, Runnable r) {
		int w = font.width(label) + 10;
		addRenderableWidget(new LobbyButton(right - w, y, w, 14, Component.literal(label), style, b -> r.run()).textScale(1f));
		return right - w - 3;
	}

	// ---------------------------------------------------------------- SETTINGS

	private void initSettings() {
		int w = Math.min(240, width - 24), x = 12, y = top() + 14;
		setting(x, y, w, Notify.styleLabel(), true, "How Squadfall tells you things in game: pop-ups (top right), lines in your chat, or both", () -> Notify.cycleStyle());
		y += 20;
		setting(x, y, w, "Do not disturb: " + (Notify.dnd() ? "ON" : "OFF"), Notify.dnd(), "No pop-ups at all (everything still goes to ALERTS)", Notify::toggleDnd);
		y += 20;
		setting(x, y, w, "Squad HUD in game: " + (SquadHud.enabled() ? "ON" : "OFF"), SquadHud.enabled(), "Your squad, ready-up and playtime reward in the top-left corner while you play", SquadHud::toggle);
		y += 28;
		setting(x, y, w, Social.inGameMessagesLabel(), true, "Private messages while you play: from everyone, only friends, or none (they're still saved)", Social::cycleInGameMessages);
		y += 20;
		setting(x, y, w, "Squad chat pop-ups in game: " + (Social.inGameSquadChat() ? "ON" : "OFF"), Social.inGameSquadChat(), "Show squad chat while you play", Social::toggleInGameSquadChat);
		y += 20;
		setting(x, y, w, "Invites in game: " + (Social.inGameInvites() ? "ON" : "OFF"), Social.inGameInvites(), "Squad invites while you play", Social::toggleInGameInvites);
	}

	private void setting(int x, int y, int w, String label, boolean on, String tip, Runnable toggle) {
		addRenderableWidget(new LobbyButton(x, y, w, 16, Component.literal(label), LobbyButton.Style.PANEL, b -> { toggle.run(); rebuildWidgets(); })
			.selected(on).textScale(1f)).setTooltip(Tooltip.create(Component.literal(tip)));
	}

	// ---------------------------------------------------------------- live updates

	@Override
	public boolean keyPressed(KeyEvent event) {
		if ((event.key() == KEY_ENTER || event.key() == KEY_NUMPAD_ENTER) && chatBox != null && chatBox.isFocused()) { send(); return true; }
		return super.keyPressed(event);
	}

	private String signature() {
		PartyClient.State s = PartyClient.state();
		StringBuilder sb = new StringBuilder(tab.name());
		if (s.party() != null) {
			sb.append(s.party().modeIp()).append(s.party().leader()).append(s.readyCount()).append(PartyClient.countdownMillis() >= 0).append(s.party().open());
			for (PartyClient.Member m : s.party().members()) sb.append(m.uuid()).append(m.ready()).append(PartyClient.serverOf(m.uuid()));
		}
		for (PartyClient.Invite i : s.invites()) sb.append(i.partyId());
		sb.append(PartyClient.joinRequests()).append(PartyClient.totalUnread()).append(Notify.version()).append(ServerModes.selectedIp());
		if (tab == Tab.PLAY) sb.append(PartyClient.countdownMillis() / 1000);
		return sb.toString();
	}

	@Override
	public void tick() {
		tickCount++;
		if (tickCount % 10 == 0 && !signature().equals(sig)) {
			boolean focused = chatBox != null && chatBox.isFocused();
			rebuildWidgets();
			if (focused && chatBox != null) { setFocused(chatBox); chatBox.setFocused(true); }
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
		if (minecraft.level != null) g.fill(0, 0, width, height, 0xB8000000);
		else Theme.background(g, width, height, tickCount + partialTick);
		g.fill(0, 47, width, 48, (Theme.ACCENT & 0xFFFFFF) | 0x50000000);
		if (tab == Tab.SQUAD) {
			Theme.panel(g, 8, top(), colW() + 8, bottom() - top(), false);
			Theme.panel(g, 16 + colW(), top(), colW() + 8, bottom() - top(), false);
		} else if (tab == Tab.PLAY) {
			int w = Math.min(220, width / 2 - 20);
			Theme.panel(g, 8, top() + 10, w + 8, 60, false);
			Theme.panel(g, w + 28, top() + 10, width - w - 40, bottom() - top() - 10, false);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		Theme.bigText(g, font, "SQUAD", 12, 10, 1.5f, Theme.ACCENT);
		Theme.bigText(g, font, "FALL", 57, 10, 1.5f, Theme.TEXT);
		if (minecraft.level != null) g.text(font, "in game", 102, 15, Theme.TEXT_DIM, false);
		if (levelButton != null) ProfileArt.levelBar(g, font, levelButton.getX(), levelButton.getY(), levelButton.getWidth(), levelButton.isHovered());
		switch (tab) {
			case SQUAD -> drawSquad(g);
			case PLAY -> drawPlay(g);
			case ALERTS -> drawAlerts(g);
			case SETTINGS -> drawSettings(g);
		}
		String msg = PartyClient.message();
		if (!msg.isEmpty()) g.centeredText(font, Theme.trim(font, msg, width - 220), width / 2, height - 21, Theme.ACTION);
	}

	private void face(GuiGraphicsExtractor g, UUID id, int x, int y, int s) {
		var skin = id == null ? null : SkinFetcher.get(id);
		if (skin != null) {
			g.blit(RenderPipelines.GUI_TEXTURED, skin.texture(), x, y, 8f, 8f, s, s, 8, 8, 64, 64);
			g.blit(RenderPipelines.GUI_TEXTURED, skin.texture(), x, y, 40f, 8f, s, s, 8, 8, 64, 64);
		} else {
			g.fill(x, y, x + s, y + s, 0xFF3A3360);
		}
	}

	private void drawSquad(GuiGraphicsExtractor g) {
		PartyClient.State s = PartyClient.state();
		int cw = colW(), x = 12;
		g.text(font, s.inSquad() ? "YOUR SQUAD " + s.party().members().size() + "/" + s.party().maxSize() : "YOUR SQUAD", x, top() + 2, Theme.ACCENT, true);
		int y = top() + 12;
		if (!s.inSquad()) g.textWithWordWrap(font, Component.literal("Just you right now. Invite friends - they can join even while they're playing."), x, y + 2, cw - 8, Theme.TEXT_DIM, false);
		String here = PartyClient.currentServer();
		if (s.party() != null) {
			for (PartyClient.Member m : s.others()) {
				if (y > bottom() - 70) break;
				String srv = PartyClient.serverOf(m.uuid());
				String st = !m.online() ? "away" : m.inGame() ? (srv.isEmpty() ? "in game" : srv.equalsIgnoreCase(here) ? "here with you" : srv) : m.ready() ? "in the lobby - READY" : "in the lobby";
				boolean lead = m.uuid().equals(s.party().leader());
				face(g, m.uuid(), x, y + 1, 16);
				int nameW = cw - 110;
				g.text(font, Theme.trim(font, (lead ? "♛ " : "") + m.name(), nameW), x + 20, y, Theme.TEXT, false);
				g.text(font, Theme.trim(font, st, nameW), x + 20, y + 9, m.online() ? (m.inGame() ? 0xFFFFB347 : Theme.ACTION) : 0xFF888888, false);
				y += 20;
			}
		}
		if (!s.invites().isEmpty()) g.text(font, Theme.trim(font, s.invites().getFirst().from() + " invited you:", cw), x, bottom() - 50, Theme.ACCENT, false);
		else if (!PartyClient.joinRequests().isEmpty()) g.text(font, Theme.trim(font, PartyClient.joinRequests().getFirst() + " wants to join:", cw), x, bottom() - 50, Theme.ACCENT, false);

		// chat feed
		x = 20 + cw;
		g.text(font, "CHAT", x, top() + 2, Theme.ACCENT, true);
		List<PartyClient.ChatLine> lines = PartyClient.chatLines();
		int cy = bottom() - 24;
		for (int i = lines.size() - 1; i >= 0 && cy > top() + 14; i--) {
			PartyClient.ChatLine c = lines.get(i);
			String text = c.system() ? c.text() : c.name() + ": " + c.text();
			List<FormattedCharSequence> wrapped = font.split(Component.literal(text), cw - 4);
			for (int k = wrapped.size() - 1; k >= 0 && cy > top() + 14; k--) {
				cy -= 10;
				boolean dm = c.name().endsWith("(to you)") || c.name().startsWith("You to");
				g.text(font, wrapped.get(k), x, cy, c.system() ? (Theme.ACCENT & 0xFFFFFF) | 0xFF000000 : dm ? 0xFFFF9AE8 : Theme.TEXT, false);
			}
		}
		if (lines.isEmpty()) g.textWithWordWrap(font, Component.literal("Squad chat and private messages show up here."), x, top() + 16, cw - 4, Theme.TEXT_DIM, false);
	}

	private void drawPlay(GuiGraphicsExtractor g) {
		PartyClient.State s = PartyClient.state();
		boolean squad = s.inSquad();
		int x = 12, w = Math.min(220, width / 2 - 20), y = top() + 14;
		g.text(font, squad ? (s.canLead() ? "SQUAD MODE (you pick)" : "SQUAD MODE (picked by your leader)") : "NEXT GAME", x, top() + 2, Theme.ACCENT, true);
		String ip = squad ? s.party().modeIp() : ServerModes.selectedIp();
		String name = squad ? s.party().modeName() : ServerModes.selectedName();
		if (ip.isEmpty()) {
			g.text(font, squad && !s.canLead() ? "Waiting for your leader..." : "No mode picked yet", x + 4, y + 8, Theme.TEXT, true);
			g.text(font, "Pick a server or a world", x + 4, y + 20, Theme.TEXT_DIM, false);
		} else {
			boolean world = ServerModes.isWorld(ip);
			Theme.round(g, x + 2, y + 2, 34, 34, 5, world ? 0xFF5CB84A : Theme.ACCENT, world ? 0xFF6B4A2A : Theme.shade(Theme.ACCENT, 0.5f));
			Theme.bigCenteredText(g, font, (name.isEmpty() ? ip : name).substring(0, 1).toUpperCase(), x + 19, y + 11, 1.5f, Theme.TEXT);
			g.text(font, Theme.trim(font, name.isEmpty() ? ip : name, w - 46), x + 42, y + 6, Theme.TEXT, true);
			g.text(font, Theme.trim(font, world ? "Singleplayer world (the leader hosts it)" : ip, w - 46), x + 42, y + 18, Theme.TEXT_DIM, false);
			if (ip.equalsIgnoreCase(PartyClient.currentServer())) g.text(font, "You're here now", x + 42, y + 28, Theme.ACTION, false);
		}
		long cd = PartyClient.countdownMillis();
		if (cd >= 0 && squad) Theme.bigCenteredText(g, font, "DROPPING IN " + (cd / 1000 + 1), x + w / 2, y + 130, 1.5f, Theme.ACTION);

		// right: who's ready
		int rx = w + 34, ry = top() + 16, rw = width - w - 52;
		if (squad) g.text(font, "READY CHECK", rx, ry, Theme.ACCENT, true);
		ry += 12;
		if (squad) {
			for (PartyClient.Member m : s.party().members()) {
				if (ry > bottom() - 24) break;
				face(g, m.uuid(), rx, ry, 12);
				boolean you = m.uuid().equals(s.you());
				String where = you ? (minecraft.level != null ? "in game" : "lobby") : m.inGame() ? "in game" : "lobby";
				g.text(font, Theme.trim(font, m.name() + (you ? " (you)" : ""), rw - 80), rx + 16, ry + 2, Theme.TEXT, false);
				g.text(font, where, rx + rw - 72, ry + 2, Theme.TEXT_DIM, false);
				g.text(font, m.ready() ? "✔ READY" : "...", rx + rw - 36, ry + 2, m.ready() ? Theme.ACTION : Theme.TEXT_DIM, false);
				ry += 16;
			}
			ry += 2;
			g.textWithWordWrap(font, Component.literal("Everyone ready = the whole squad drops in together, even from different games."), rx, ry, rw, Theme.TEXT_DIM, false);
		}
		// recent games, each with PICK to play it again
		List<Progression.Played> games = Progression.recentGames();
		int gy = recentTop(s);
		g.text(font, "RECENT GAMES", rx, gy - 11, Theme.ACCENT, true);
		if (games.isEmpty() && gy + 10 < bottom()) g.text(font, Theme.trim(font, "Games you play show up here", rw), rx, gy + 2, Theme.TEXT_DIM, false);
		for (Progression.Played p : games) {
			if (gy + 14 > bottom() - 2) break;
			String info = p.minutes() + " min" + (p.with().isEmpty() ? "" : " with " + p.with());
			int nameW = rw - 40;
			g.text(font, Theme.trim(font, p.name(), nameW / 2), rx, gy + 3, Theme.TEXT, false);
			g.text(font, Theme.trim(font, info, nameW / 2 - 4), rx + nameW / 2 + 4, gy + 3, Theme.TEXT_DIM, false);
			gy += 16;
		}
	}

	private void drawAlerts(GuiGraphicsExtractor g) {
		List<Notify.Alert> all = Notify.all();
		int rows = alertRows();
		int y = top() + 4, w = width - 24;
		if (all.isEmpty()) g.centeredText(font, "No alerts yet. Messages, invites, rewards and squad news show up here.", width / 2, top() + 30, Theme.TEXT_DIM);
		long now = System.currentTimeMillis();
		for (int i = 0; i < rows; i++) {
			int idx = alertPage * rows + i;
			if (idx >= all.size()) break;
			Notify.Alert a = all.get(idx);
			Theme.round(g, 12, y, w, alertRowH() - 3, 5, 0x70000000, 0x50000000);
			g.fill(12, y + 3, 14, y + alertRowH() - 6, a.kind().color);
			if (a.face() != null && SkinFetcher.get(a.face()) != null) face(g, a.face(), 18, y + 3, 17);
			else {
				Theme.round(g, 18, y + 3, 17, 17, 4, a.kind().color, Theme.shade(a.kind().color, 0.6f));
				g.centeredText(font, a.kind().icon, 27, y + 8, Theme.TEXT_DARK);
			}
			int textW = w - 200;
			g.text(font, Theme.trim(font, a.title(), textW), 40, y + 3, (a.kind().color & 0xFFFFFF) | 0xFF000000, false);
			g.text(font, Theme.trim(font, a.text(), textW), 40, y + 12, Theme.TEXT, false);
			String ago = ago(now - a.time());
			g.text(font, ago, 40 + Math.min(textW, font.width(Theme.trim(font, a.title(), textW))) + 6, y + 3, Theme.TEXT_DIM, false);
			y += alertRowH();
		}
	}

	private static String ago(long ms) {
		long s = ms / 1000;
		if (s < 60) return "now";
		if (s < 3600) return (s / 60) + "m";
		return (s / 3600) + "h";
	}

	private void drawSettings(GuiGraphicsExtractor g) {
		g.text(font, "POP-UPS", 12, top() + 2, Theme.ACCENT, true);
		g.text(font, "WHILE YOU PLAY", 12, top() + 14 + 62 - 10, Theme.ACCENT, true);
		int x = Math.min(240, width - 24) + 24;
		if (x + 100 < width) g.textWithWordWrap(font, Component.literal("Pop-ups show in the top-right corner in the lobby and in game. Everything is also saved in ALERTS with a button to act on it."),
			x, top() + 16, width - x - 12, Theme.TEXT_DIM, false);
	}
}
