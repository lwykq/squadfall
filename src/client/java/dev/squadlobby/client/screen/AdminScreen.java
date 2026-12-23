package dev.squadlobby.client.screen;

import dev.squadlobby.client.Admin;
import dev.squadlobby.client.LobbyConfig;
import dev.squadlobby.client.Progression;
import dev.squadlobby.client.Shop;
import dev.squadlobby.client.party.PartyClient;
import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.Notify;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/**
 * Admin tools (only for friedalez): give yourself XP, levels and coins, unlock everything, roll a new shop,
 * finish challenges, test every kind of pop-up, and send announcements to your squad.
 */
public class AdminScreen extends Screen {
	private final Screen parent;
	private EditBox announce;
	private String status = "";
	private String confirm = "";
	private int tickCount;
	private int[] sectionY = new int[5];

	public AdminScreen(Screen parent) {
		super(Component.literal("Admin"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		if (!Admin.isMe()) { minecraft.gui.setScreen(parent); return; }
		int x = 14, w = width - 28;
		int cols = width >= 400 ? 4 : 3;
		int bw = (w - (cols - 1) * 4) / cols;
		int y = 44;

		sectionY[0] = y;
		y += 10;
		Object[][] progress = {
			{"+500 XP", (Runnable) () -> { Progression.addXp(500); done("+500 XP"); }},
			{"+1 LEVEL", (Runnable) () -> { Progression.addXp(Progression.XP_PER_LEVEL); done("+1 level"); }},
			{"+10 LEVELS", (Runnable) () -> { Progression.addXp(Progression.XP_PER_LEVEL * 10); done("+10 levels"); }},
			{"MAX LEVEL", (Runnable) () -> { Progression.addXp(Progression.XP_PER_LEVEL * Progression.MAX_LEVEL); done("Max level!"); }},
			{"+1,000 COINS", (Runnable) () -> { Progression.addCoins(1000); done("+1,000 coins"); }},
			{"+10,000 COINS", (Runnable) () -> { Progression.addCoins(10_000); done("+10,000 coins"); }},
			{confirm.equals("level") ? "SURE? RESET" : "RESET LEVEL", (Runnable) () -> twice("level", () -> { LobbyConfig.set("xp", "0"); done("Level reset to 1"); })},
			{confirm.equals("coins") ? "SURE? RESET" : "RESET COINS", (Runnable) () -> twice("coins", () -> { LobbyConfig.set("coins", "0"); done("Coins reset to 0"); })},
		};
		y = grid(progress, x, y, bw, cols);

		sectionY[1] = y + 4;
		y += 14;
		Object[][] unlocks = {
			{"UNLOCK ALL: " + (Admin.unlockAll() ? "ON" : "OFF"), (Runnable) () -> { Admin.setUnlockAll(!Admin.unlockAll()); done(Admin.unlockAll() ? "Everything unlocked (your level stays the same)" : "Unlock-all off"); }},
			{"BUY WHOLE SHOP", (Runnable) () -> { for (Shop.Item i : Shop.all()) Progression.grant(i.kind(), i.id()); done("You own every shop item"); }},
			{"NEW SHOP ITEMS", (Runnable) () -> { Shop.shuffle(); done("New items in the shop"); }},
			{"ADMIN BADGE: " + (Admin.showBadge() ? "ON" : "OFF"), (Runnable) () -> { Admin.setShowBadge(!Admin.showBadge()); PartyClient.profileChanged(); done(Admin.showBadge() ? "Others see your ADMIN badge" : "ADMIN badge hidden"); }},
		};
		y = grid(unlocks, x, y, bw, cols);

		sectionY[2] = y + 4;
		y += 14;
		Object[][] tests = {
			{"FINISH CHALLENGES", (Runnable) () -> { finishChallenges(); done("Today's and this week's challenges done"); }},
			{"PLAYTIME REWARD", (Runnable) () -> { LobbyConfig.set("playChunk", Integer.toString(Progression.PLAY_CHUNK_MINUTES - 1)); Progression.playMinute(PartyClient.squadmateHere()); done("Playtime reward given"); }},
			{"LOGIN REWARD", (Runnable) () -> { LobbyConfig.set("loginDay", java.time.LocalDate.now().minusDays(1).toString()); Progression.dailyLogin(); done("Login reward given"); }},
			{"TEST POP-UPS", (Runnable) this::testPopups},
			{"FREE SPINS: " + ("1".equals(LobbyConfig.get("adminSpins", "0")) ? "ON" : "OFF"), (Runnable) () -> {
				boolean on = !"1".equals(LobbyConfig.get("adminSpins", "0"));
				LobbyConfig.set("adminSpins", on ? "1" : "0");
				done(on ? "Spin the daily wheel as often as you like" : "One spin a day again");
			}},
			{"OPEN DAILY SPIN", (Runnable) () -> minecraft.gui.setScreen(new SpinScreen(this))},
			{"CHECK GOALS", (Runnable) () -> { Progression.checkGoals(); done("Goals checked"); }},
			{"CLEAR ALERTS", (Runnable) () -> { Notify.clear(); done("Alerts cleared"); }},
		};
		y = grid(tests, x, y, bw, cols);

		sectionY[3] = y + 4;
		y += 14;
		announce = addRenderableWidget(new EditBox(font, x, y, w - 64, 16, Component.literal("Announcement")));
		announce.setMaxLength(100);
		announce.setHint(Component.literal("Announcement to your squad..."));
		addRenderableWidget(new LobbyButton(x + w - 60, y, 60, 16, Component.literal("SEND"), LobbyButton.Style.DANGER, b -> sendAnnouncement()).textScale(1f))
			.setTooltip(Tooltip.create(Component.literal("Everyone in your squad gets it as a pop-up")));

		addRenderableWidget(new LobbyButton(14, height - 26, 70, 18, Component.literal("< BACK"), LobbyButton.Style.PANEL, b -> onClose()));
		addRenderableWidget(new LobbyButton(width - 14 - 150, height - 26, 150, 18, Component.literal("PLAYERS (control others)"), LobbyButton.Style.DANGER,
			b -> minecraft.gui.setScreen(new AdminPlayersScreen(this, null)))).setTooltip(Tooltip.create(Component.literal("Max level, gifts, reset locker, kick from game, ban, make admin")));
	}

	private int grid(Object[][] buttons, int x, int y, int bw, int cols) {
		for (int i = 0; i < buttons.length; i++) {
			Runnable r = (Runnable) buttons[i][1];
			String label = (String) buttons[i][0];
			addRenderableWidget(new LobbyButton(x + (i % cols) * (bw + 4), y + (i / cols) * 18, bw, 16, Component.literal(label),
				label.startsWith("SURE") ? LobbyButton.Style.DANGER : LobbyButton.Style.PANEL, b -> r.run()).textScale(1f));
		}
		return y + ((buttons.length + cols - 1) / cols) * 18;
	}

	/** Dangerous buttons need two clicks. */
	private void twice(String what, Runnable r) {
		if (confirm.equals(what)) { confirm = ""; r.run(); return; }
		confirm = what;
		status = "Click again to confirm";
		rebuildWidgets();
	}

	private void done(String msg) {
		status = msg;
		confirm = "";
		PartyClient.profileChanged();
		rebuildWidgets();
	}

	private void finishChallenges() {
		for (Progression.Challenge c : Progression.daily()) Progression.event(c.event(), c.goal());
		for (Progression.Challenge c : Progression.weekly()) Progression.event(c.event(), c.goal());
	}

	private void testPopups() {
		var me = minecraft.getUser();
		Notify.push(Notify.Kind.MESSAGE, "Squadmate", "Hey! Want to play?", me.getProfileId(), me.getName(), "");
		Notify.push(Notify.Kind.INVITE, me.getName() + " invited you to their squad", "JOIN from the Squadfall menu", me.getProfileId(), me.getName(), "");
		Notify.push(Notify.Kind.FRIEND, "A friend is online", "In the lobby", null, "", "");
		Notify.push(Notify.Kind.READY, "Squad mode: Survival", "Ready up from here: Esc > SQUADFALL > PLAY", null, "", "play");
		Notify.push(Notify.Kind.ADMIN, "Admin test", "Pop-ups are working", null, "", "");
		done("Sent 5 test pop-ups (also in ALERTS)");
	}

	private void sendAnnouncement() {
		String text = announce.getValue().strip();
		if (text.isEmpty()) return;
		if (!PartyClient.state().inSquad()) { status = "Nobody in your squad to announce to"; return; }
		PartyClient.announce(text);
		announce.setValue("");
		status = "Announcement sent to your squad";
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if ((event.key() == 257 || event.key() == 335) && announce != null && announce.isFocused()) { sendAnnouncement(); return true; }
		return super.keyPressed(event);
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
		Theme.panel(g, 8, 36, width - 16, height - 36 - 32, false);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		Theme.bigText(g, font, "ADMIN", 14, 12, 2f, Theme.DANGER);
		String who = "Signed in as " + minecraft.getUser().getName() + "  •  LV " + Progression.level() + "  •  ◆ " + Progression.coins();
		g.text(font, who, width - 14 - font.width(who), 18, Theme.TEXT_DIM, false);
		String[] labels = {"LEVEL & COINS", "UNLOCKS & SHOP", "TESTS", "ANNOUNCE"};
		for (int i = 0; i < labels.length; i++) g.text(font, labels[i], 14, sectionY[i], Theme.ACCENT, true);
		if (!status.isEmpty()) g.centeredText(font, Theme.trim(font, status, width - 120), width / 2 + 40, height - 21, Theme.ACTION);
	}
}
