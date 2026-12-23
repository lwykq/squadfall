package dev.squadlobby.client.screen;

import dev.squadlobby.client.party.Dms;
import dev.squadlobby.client.party.PartyClient;
import dev.squadlobby.client.party.Profile;
import dev.squadlobby.client.party.Social;
import dev.squadlobby.client.skins.SkinFetcher;
import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.UUID;

/**
 * A private chat with one friend. Messages reach them whether they're in the lobby, in a game, or offline
 * (then they get it next time they open Minecraft). Your messages show Sent / Delivered / Seen.
 */
public class ConversationScreen extends Screen {
	private static final int KEY_ENTER = 257, KEY_NUMPAD_ENTER = 335;
	private final Screen parent;
	private final String name;
	private EditBox input;
	private int tickCount;
	private int scroll; // messages scrolled up from the bottom
	private static String draft = "";

	public ConversationScreen(Screen parent, String name) {
		super(Component.literal("Messages"));
		this.parent = parent;
		this.name = name;
	}

	private int panelW() { return Math.min(380, width - 40); }
	private int panelX() { return (width - panelW()) / 2; }

	@Override
	protected void init() {
		PartyClient.watch(name);
		PartyClient.markRead(name);
		int x = panelX(), w = panelW();
		input = addRenderableWidget(new EditBox(font, x + 6, height - 42, w - 60, 16, Component.literal("Message")));
		input.setMaxLength(160);
		input.setHint(Component.literal("Message " + name + "..."));
		input.setValue(draft);
		input.setResponder(v -> draft = v);
		setInitialFocus(input);
		addRenderableWidget(new LobbyButton(x + w - 50, height - 42, 44, 16, Component.literal("SEND"), LobbyButton.Style.ACTION, b -> send()).textScale(1f));

		addRenderableWidget(new LobbyButton(x, 8, 56, 16, Component.literal("< BACK"), LobbyButton.Style.PANEL, b -> onClose()));
		Profile.Card card = PartyClient.cardOf(name);
		int bx = x + w;
		bx -= 52;
		addRenderableWidget(new LobbyButton(bx, 8, 52, 16, Component.literal("PROFILE"), LobbyButton.Style.PANEL,
			b -> minecraft.gui.setScreen(new ProfileScreen(this, name))));
		bx -= 54;
		addRenderableWidget(new LobbyButton(bx, 8, 52, 16, Component.literal("INVITE"), LobbyButton.Style.ACTION, b -> PartyClient.invite(name)).textScale(1f))
			.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Invite " + name + " to your squad (works while they're in a game)")));
		if (card.online() && card.inGame() && !card.server().isEmpty()) {
			bx -= 46;
			addRenderableWidget(new LobbyButton(bx, 8, 44, 16, Component.literal("JOIN"), LobbyButton.Style.ACTION, b -> ProfileScreen.joinGame(minecraft, this, card)).textScale(1f))
				.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Go to " + card.server() + " where " + name + " is playing")));
		}
		// scroll older messages
		addRenderableWidget(new LobbyButton(x + w - 18, 36, 14, 14, Component.literal("▲"), LobbyButton.Style.PANEL, b -> scroll++));
		addRenderableWidget(new LobbyButton(x + w - 18, height - 70, 14, 14, Component.literal("▼"), LobbyButton.Style.PANEL, b -> scroll = Math.max(0, scroll - 1)));
	}

	private void send() {
		String t = input.getValue().strip();
		if (t.isEmpty()) return;
		PartyClient.dm(name, t);
		input.setValue("");
		draft = "";
		scroll = 0;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == KEY_ENTER || event.key() == KEY_NUMPAD_ENTER) { send(); return true; }
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sx, double sy) {
		if (sy > 0) scroll++;
		else if (sy < 0) scroll = Math.max(0, scroll - 1);
		return true;
	}

	private int lastVersion = -1;

	@Override
	public void tick() {
		tickCount++;
		if (Dms.version() != lastVersion) { // a new message arrived while you're looking: it's read (and they see "Seen")
			lastVersion = Dms.version();
			PartyClient.markRead(name);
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
		Theme.panel(g, panelX(), 30, panelW(), height - 30 - 50, false);
		Theme.panel(g, panelX(), height - 48, panelW(), 28, false);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		int x = panelX(), w = panelW();

		// header: face, name, what they're doing
		UUID id = PartyClient.uuidOf(name);
		var skin = id == null ? null : SkinFetcher.get(id);
		int hx = x + 62;
		if (skin != null) {
			g.blit(RenderPipelines.GUI_TEXTURED, skin.texture(), hx, 6, 8f, 8f, 20, 20, 8, 8, 64, 64);
			g.blit(RenderPipelines.GUI_TEXTURED, skin.texture(), hx, 6, 40f, 8f, 20, 20, 8, 8, 64, 64);
		} else {
			Theme.round(g, hx, 6, 20, 20, 4, 0xFF3A3360, 0xFF241F40);
			g.centeredText(font, name.substring(0, 1).toUpperCase(), hx + 10, 12, Theme.TEXT);
		}
		String where = PartyClient.presenceOf(name);
		int textW = Math.max(30, x + w - 160 - (hx + 26));
		g.text(font, Theme.trim(font, name + (Social.muted(name) ? " (muted)" : ""), textW), hx + 26, 7, Theme.TEXT, true);
		g.text(font, Theme.trim(font, where != null ? where : "Offline - gets your messages when they're back", textW), hx + 26, 17, where != null ? Theme.ACTION : Theme.TEXT_DIM, false);

		// messages, newest at the bottom, as bubbles: theirs on the left, yours on the right
		List<Dms.Msg> msgs = Dms.conversation(name);
		int top = 34, bottomY = height - 56;
		int maxW = w * 2 / 3;
		int y = bottomY;
		scroll = Math.min(scroll, Math.max(0, msgs.size() - 1));
		int lastMine = -1;
		for (int i = msgs.size() - 1; i >= 0; i--) if (msgs.get(i).mine) { lastMine = i; break; }
		g.enableScissor(x, top, x + w, bottomY + 2);
		for (int i = msgs.size() - 1 - scroll; i >= 0 && y > top; i--) {
			Dms.Msg c = msgs.get(i);
			List<FormattedCharSequence> wrapped = font.split(Component.literal(c.text), maxW - 12);
			int bh = wrapped.size() * 10 + 6;
			if (i == lastMine) { // status under your newest message
				String st = c.status == Dms.SEEN ? "Seen" : c.status == Dms.DELIVERED ? "Delivered" : where != null ? "Sent" : "Sent - they'll get it when they're on";
				y -= 10;
				g.text(font, st, x + w - 22 - font.width(st), y, c.status == Dms.SEEN ? Theme.ACTION : Theme.TEXT_DIM, false);
			}
			y -= bh + 4;
			int bw = 0;
			for (FormattedCharSequence s : wrapped) bw = Math.max(bw, font.width(s));
			bw += 12;
			int bx = c.mine ? x + w - 22 - bw : x + 8;
			int top1 = c.mine ? (Theme.ACCENT & 0xFFFFFF) | 0xE0000000 : 0xE02A2440;
			Theme.round(g, bx, y, bw, bh, 5, top1, Theme.shade(top1, 0.8f));
			for (int k = 0; k < wrapped.size(); k++) g.text(font, wrapped.get(k), bx + 6, y + 4 + k * 10, c.mine ? Theme.TEXT_DARK : Theme.TEXT, false);
		}
		g.disableScissor();
		if (msgs.isEmpty()) {
			g.centeredText(font, "Say hi to " + name + "!", width / 2, height / 2 - 16, Theme.TEXT);
			g.centeredText(font, "They get it in the lobby, in a game, or next time they're online.", width / 2, height / 2 - 4, Theme.TEXT_DIM);
			g.centeredText(font, "Messages use a public relay: don't share passwords or personal info.", width / 2, height / 2 + 8, Theme.TEXT_DIM);
		}
		String msg = PartyClient.message();
		if (!msg.isEmpty() && !msg.startsWith(name + ":")) g.centeredText(font, msg, width / 2, height - 16, Theme.ACCENT);
	}
}
