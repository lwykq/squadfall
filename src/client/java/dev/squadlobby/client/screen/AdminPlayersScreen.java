package dev.squadlobby.client.screen;

import com.google.gson.JsonObject;
import dev.squadlobby.client.party.Admins;
import dev.squadlobby.client.party.PartyClient;
import dev.squadlobby.client.party.Profile;
import dev.squadlobby.client.party.Social;
import dev.squadlobby.client.skins.SkinFetcher;
import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Admin > PLAYERS: pick anyone who uses Squadfall (your friends, squadmates, or type any name) and:
 * give max level / levels / coins, gift any item, send an admin message, reset their look or locker,
 * disconnect them from their game, and (owner only) ban / unban and make / remove admins.
 * Every command is signed, so only real admins can do this. The player always sees what an admin did.
 */
public class AdminPlayersScreen extends Screen {
	private final Screen parent;
	private String selected;
	private EditBox findBox, msgBox;
	private String status = "";
	private int statusColor = Theme.TEXT_DIM;
	private String confirm = "";
	private int page, tickCount;
	private final List<String> people = new ArrayList<>();

	public AdminPlayersScreen(Screen parent, String select) {
		super(Component.literal("Players"));
		this.parent = parent;
		this.selected = select;
	}

	private int listW() { return Math.min(170, width / 2 - 20); }
	private int rightX() { return 12 + listW() + 14; }
	private int rightW() { return width - rightX() - 12; }
	private int rowH() { return 18; }
	private int rows() { return Math.max(1, (height - 72 - 34) / rowH()); }

	@Override
	protected void init() {
		if (!dev.squadlobby.client.Admin.isMe()) { minecraft.gui.setScreen(parent); return; }
		people.clear();
		Map<String, String> all = new LinkedHashMap<>();
		var s = PartyClient.state();
		for (var m : s.others()) all.putIfAbsent(m.name().toLowerCase(Locale.ROOT), m.name());
		for (String n : Social.people()) all.putIfAbsent(n.toLowerCase(Locale.ROOT), n);
		for (var e : Admins.adminList()) all.putIfAbsent(e.name().toLowerCase(Locale.ROOT), e.name());
		for (String n : Admins.banList().values()) all.putIfAbsent(n.toLowerCase(Locale.ROOT), n);
		if (selected != null) all.putIfAbsent(selected.toLowerCase(Locale.ROOT), selected);
		all.remove(minecraft.getUser().getName().toLowerCase(Locale.ROOT));
		people.addAll(all.values());
		for (String n : people) PartyClient.watch(n);

		// left: find anyone + the list
		int x = 12, w = listW();
		findBox = addRenderableWidget(new EditBox(font, x, 34, w - 44, 16, Component.literal("Find")));
		findBox.setMaxLength(16);
		findBox.setHint(Component.literal("Any Minecraft name"));
		addRenderableWidget(new LobbyButton(x + w - 40, 34, 40, 16, Component.literal("PICK"), LobbyButton.Style.PANEL, b -> pickTyped()).textScale(1f));
		int rows = rows();
		int pages = Math.max(1, (people.size() + rows - 1) / rows);
		page = Math.min(page, pages - 1);
		int y = 56;
		for (int i = 0; i < rows; i++) {
			int idx = page * rows + i;
			if (idx >= people.size()) break;
			String n = people.get(idx);
			addRenderableWidget(new LobbyButton(x, y, w, rowH() - 2, Component.empty(), LobbyButton.Style.PANEL, b -> select(n)).selected(n.equalsIgnoreCase(selected)));
			y += rowH();
		}
		if (pages > 1) {
			LobbyButton prev = addRenderableWidget(new LobbyButton(x + w - 50, height - 26, 24, 18, Component.literal("<"), LobbyButton.Style.PANEL, b -> { page--; rebuildWidgets(); }));
			LobbyButton next = addRenderableWidget(new LobbyButton(x + w - 24, height - 26, 24, 18, Component.literal(">"), LobbyButton.Style.PANEL, b -> { page++; rebuildWidgets(); }));
			prev.active = page > 0;
			next.active = page < pages - 1;
		}

		// right: what you can do to them
		if (selected != null) {
			int rx = rightX(), rw = rightW(), ry = 74;
			int third = (rw - 8) / 3, half = (rw - 4) / 2;
			boolean can = Admins.canCommand(), owner = Admins.isOwner();
			String who = selected;
			cmd(rx, ry, third, "MAX LEVEL", "maxlevel", null, can, "Give " + who + " max level (unlocks the whole pass)");
			JsonObject ten = new JsonObject(); ten.addProperty("amount", 10);
			cmd(rx + third + 4, ry, third, "+10 LEVELS", "levels", ten, can, "Give " + who + " 10 levels");
			JsonObject coins = new JsonObject(); coins.addProperty("amount", 1000);
			cmd(rx + 2 * (third + 4), ry, third, "+1,000 COINS", "coins", coins, can, "Give " + who + " 1,000 coins");
			ry += 20;
			addRenderableWidget(new LobbyButton(rx, ry, half, 16, Component.literal("GIFT AN ITEM..."), LobbyButton.Style.ACTION,
				b -> minecraft.gui.setScreen(new AdminGiftScreen(this, who))).textScale(1f)).active = can;
			cmd(rx + half + 4, ry, half, "KICK FROM GAME", "kick", null, can, "Disconnect " + who + " from the server or world they're playing on");
			ry += 20;
			twice(rx, ry, half, "RESET LOOK", "resetlook", can, "Put " + who + " back in default cosmetics (they keep their items)");
			twice(rx + half + 4, ry, half, "RESET LOCKER", "resetlocker", can, "Reset " + who + "'s look AND remove their shop items (pass items stay)");
			ry += 26;
			boolean banned = Admins.bannedName(who);
			LobbyButton ban = addRenderableWidget(new LobbyButton(rx, ry, half, 16, Component.literal(confirm.equals("ban") ? "SURE? " + (banned ? "UNBAN" : "BAN") : banned ? "UNBAN" : "BAN"),
				banned ? LobbyButton.Style.PANEL : LobbyButton.Style.DANGER, b -> {
					if (!confirm.equals("ban")) { confirm = "ban"; rebuildWidgets(); return; }
					confirm = "";
					Admins.setBanned(who, !banned, this::result);
				}).textScale(1f));
			ban.active = owner;
			ban.setTooltip(Tooltip.create(Component.literal(owner ? (banned ? "Let " + who + " use squads, friends and messages again" : "Turn off squads, friends and messages for " + who + ": everyone ignores them")
				: "Only the owner can ban")));
			boolean isAdmin = Admins.listed(PartyClient.uuidOf(who));
			LobbyButton adm = addRenderableWidget(new LobbyButton(rx + half + 4, ry, half, 16, Component.literal(confirm.equals("admin") ? "SURE?" : isAdmin ? "REMOVE ADMIN" : "MAKE ADMIN"),
				LobbyButton.Style.PANEL, b -> {
					if (!confirm.equals("admin")) { confirm = "admin"; rebuildWidgets(); return; }
					confirm = "";
					if (isAdmin) Admins.removeAdmin(who, this::result);
					else Admins.command(who, "adminoffer", null, r -> result(r.startsWith("Sent") ? "Admin offered to " + who + ": they become an admin as soon as their game answers" : r));
				}).textScale(1f));
			adm.active = owner;
			adm.setTooltip(Tooltip.create(Component.literal(owner ? (isAdmin ? "Take " + who + "'s admin away" : "Give " + who + " the admin tools (not ban or admin)") : "Only the owner can give or take admin")));
			ry += 26;
			msgBox = addRenderableWidget(new EditBox(font, rx, ry, rw - 54, 16, Component.literal("Message")));
			msgBox.setMaxLength(120);
			msgBox.setHint(Component.literal("Admin message to " + who + "..."));
			addRenderableWidget(new LobbyButton(rx + rw - 50, ry, 50, 16, Component.literal("SEND"), LobbyButton.Style.ACTION, b -> sendMsg()).textScale(1f)).active = can;
		}
		addRenderableWidget(new LobbyButton(12, height - 26, 70, 18, Component.literal("< BACK"), LobbyButton.Style.PANEL, b -> onClose()));
	}

	private void cmd(int x, int y, int w, String label, String cmd, JsonObject args, boolean can, String tip) {
		String who = selected;
		LobbyButton b = addRenderableWidget(new LobbyButton(x, y, w, 16, Component.literal(label), LobbyButton.Style.PANEL,
			btn -> { status = "Sending..."; statusColor = Theme.TEXT_DIM; Admins.command(who, cmd, args, this::result); }).textScale(1f));
		b.active = can;
		b.setTooltip(Tooltip.create(Component.literal(tip)));
	}

	/** Commands that are hard to undo need two clicks. */
	private void twice(int x, int y, int w, String label, String cmd, boolean can, String tip) {
		String who = selected;
		LobbyButton b = addRenderableWidget(new LobbyButton(x, y, w, 16, Component.literal(confirm.equals(cmd) ? "SURE? " + label : label),
			confirm.equals(cmd) ? LobbyButton.Style.DANGER : LobbyButton.Style.PANEL, btn -> {
				if (!confirm.equals(cmd)) { confirm = cmd; rebuildWidgets(); return; }
				confirm = "";
				Admins.command(who, cmd, null, this::result);
				rebuildWidgets();
			}).textScale(1f));
		b.active = can;
		b.setTooltip(Tooltip.create(Component.literal(tip)));
	}

	private void result(String r) {
		status = r;
		statusColor = r.startsWith("Couldn't") || r.startsWith("Only") || r.startsWith("This computer") ? Theme.DANGER : Theme.ACTION;
		rebuildWidgets();
	}

	private void select(String n) {
		selected = n;
		confirm = "";
		status = "";
		PartyClient.watch(n);
		rebuildWidgets();
	}

	private void pickTyped() {
		String n = findBox.getValue().strip();
		if (n.length() >= 3) select(n);
	}

	private void sendMsg() {
		if (msgBox == null || selected == null) return;
		String t = msgBox.getValue().strip();
		if (t.isEmpty()) return;
		JsonObject a = new JsonObject();
		a.addProperty("text", t);
		Admins.command(selected, "msg", a, this::result);
		msgBox.setValue("");
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == 257 || event.key() == 335) {
			if (msgBox != null && msgBox.isFocused()) { sendMsg(); return true; }
			if (findBox != null && findBox.isFocused()) { pickTyped(); return true; }
		}
		return super.keyPressed(event);
	}

	@Override
	public void tick() {
		tickCount++;
		if (tickCount % 40 == 0 && (msgBox == null || !msgBox.isFocused()) && !findBox.isFocused()) rebuildWidgets(); // live status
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
		Theme.panel(g, rightX() - 6, 30, rightW() + 12, height - 30 - 34, false);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		Theme.bigText(g, font, "PLAYERS", 12, 10, 2f, Theme.DANGER);
		String role = Admins.isOwner() ? "OWNER" : Admins.canCommand() ? "ADMIN" : "NO ADMIN KEY ON THIS COMPUTER";
		g.text(font, role, 12 + font.width("PLAYERS") * 2 + 10, 16, Admins.canCommand() ? 0xFFFFD54A : Theme.DANGER, false);
		// the list
		int x = 12, w = listW(), y = 56, rows = rows();
		if (people.isEmpty()) g.textWithWordWrap(font, Component.literal("Type a name above, or add friends."), x, y + 4, w, Theme.TEXT_DIM, false);
		for (int i = 0; i < rows; i++) {
			int idx = page * rows + i;
			if (idx >= people.size()) break;
			String n = people.get(idx);
			UUID id = PartyClient.uuidOf(n);
			face(g, id, x + 3, y + 2, 12);
			boolean banned = Admins.bannedName(n), adm = Admins.listed(id);
			Profile.Card c = PartyClient.cardOf(n);
			g.text(font, Theme.trim(font, n, w - 60), x + 19, y + 4, banned ? Theme.DANGER : Theme.TEXT, false);
			String tag = banned ? "BANNED" : adm ? "ADMIN" : c.online() ? (c.inGame() ? "IN GAME" : "ONLINE") : "";
			if (!tag.isEmpty()) g.text(font, tag, x + w - font.width(tag) - 4, y + 4, banned ? Theme.DANGER : adm ? 0xFFFF4D6D : c.inGame() ? 0xFFFFB347 : Theme.ACTION, false);
			y += rowH();
		}
		// the selected player
		int rx = rightX(), rw = rightW();
		if (selected == null) {
			g.textWithWordWrap(font, Component.literal("Pick a player on the left (or type any name) to give them levels, coins or items, reset their locker, disconnect them, ban them or make them an admin."),
				rx, 40, rw, Theme.TEXT_DIM, false);
		} else {
			UUID id = PartyClient.uuidOf(selected);
			face(g, id, rx, 36, 24);
			Profile.Card c = PartyClient.cardOf(selected);
			g.text(font, Theme.trim(font, selected, rw - 30), rx + 30, 37, Theme.TEXT, true);
			String st = Admins.bannedName(selected) ? "Banned" : !c.online() ? "Offline (commands wait for them)" : c.inGame() ? (c.server().isEmpty() ? "In a game" : "Playing on " + c.server()) : c.where();
			g.text(font, Theme.trim(font, st + (c.level() > 0 ? "  •  LV " + c.level() : ""), rw - 30), rx + 30, 49, c.online() ? Theme.ACTION : Theme.TEXT_DIM, false);
			g.text(font, "GIVE / CONTROL", rx, 64, Theme.ACCENT, true);
			g.text(font, "OWNER ONLY", rx, 74 + 20 + 20 + 20 + 6 - 10, Theme.ACCENT, true);
			if (msgBox != null) g.text(font, "ADMIN MESSAGE", rx, msgBox.getY() - 10, Theme.ACCENT, true);
		}
		if (!status.isEmpty()) g.centeredText(font, Theme.trim(font, status, width - 120), width / 2 + 40, height - 21, statusColor);
	}

	private void face(GuiGraphicsExtractor g, UUID id, int x, int y, int s) {
		var skin = id == null ? null : SkinFetcher.get(id);
		if (skin != null) {
			g.blit(RenderPipelines.GUI_TEXTURED, skin.texture(), x, y, 8f, 8f, s, s, 8, 8, 64, 64);
			g.blit(RenderPipelines.GUI_TEXTURED, skin.texture(), x, y, 40f, 8f, s, s, 8, 8, 64, 64);
		} else g.fill(x, y, x + s, y + s, 0xFF3A3360);
	}
}
