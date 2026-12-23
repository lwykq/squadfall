package dev.squadlobby.client.screen;

import dev.squadlobby.client.Progression;
import dev.squadlobby.client.Shop;
import dev.squadlobby.client.Sfx;
import dev.squadlobby.client.party.Gifts;
import dev.squadlobby.client.party.PartyClient;
import dev.squadlobby.client.skins.Gear;
import dev.squadlobby.client.skins.SkinFetcher;
import dev.squadlobby.client.skins.SkinLibrary;
import dev.squadlobby.client.ui.LobbyAvatar;
import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.ProfileArt;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.List;

/**
 * "You got a gift!": a wrapped present wobbles, you click OPEN, it bursts open and shows what's inside, on your
 * character if it's something to wear. Then EQUIP it, SAY THANKS to whoever sent it, or open the NEXT gift.
 */
public class GiftRevealScreen extends Screen {
	private final Screen parent;
	private Gifts.Pending gift;
	private int tickCount, openedAt = -1;
	private String status = "";
	private float[] confetti;
	private long emoteStart;

	public GiftRevealScreen(Screen parent) {
		super(Component.literal("Gift"));
		this.parent = parent;
		List<Gifts.Pending> p = Gifts.pending();
		gift = p.isEmpty() ? null : p.getFirst();
	}

	private boolean open() { return openedAt >= 0 && tickCount - openedAt >= 14; }

	@Override
	protected void init() {
		if (gift == null) { minecraft.gui.setScreen(parent); return; }
		int cx = width / 2;
		if (openedAt < 0) {
			addRenderableWidget(new LobbyButton(cx - 50, height - 64, 100, 26, Component.literal("OPEN"), LobbyButton.Style.ACTION, b -> {
				openedAt = tickCount;
				Sfx.drop();
				rebuildWidgets();
			}).textScale(1.5f));
		} else if (open()) {
			if (wearable()) {
				int ah = Math.max(60, height - 150), aw = (int) (ah * 0.7f);
				LobbyAvatar a = LobbyAvatar.create(aw, ah, this::previewSkin);
				if (a != null) {
					a.emote(() -> gift.kind() == Progression.Kind.EMOTE ? gift.id() : "", () -> emoteStart)
						.facing(gift.kind() == Progression.Kind.BACK ? 200f : 24f).followMouse(false)
						.glow(() -> gift.kind() == Progression.Kind.PAD ? Progression.color(Progression.PADS, gift.id()) : 0);
					addRenderableWidget(a.place(cx - aw / 2, 52, aw, ah));
				}
			}
			int y = height - 44, bw = 84;
			int count = 2 + (gift.fromId() != null && !gift.admin() ? 1 : 0);
			int x = cx - (count * bw + (count - 1) * 4) / 2;
			addRenderableWidget(new LobbyButton(x, y, bw, 18, Component.literal("EQUIP"), LobbyButton.Style.ACTION, b -> {
				status = Shop.equip(gift.kind(), gift.id());
				emoteStart = System.currentTimeMillis();
			}).textScale(1f));
			x += bw + 4;
			if (gift.fromId() != null && !gift.admin()) {
				addRenderableWidget(new LobbyButton(x, y, bw, 18, Component.literal("SAY THANKS"), LobbyButton.Style.PANEL, b -> {
					PartyClient.dm(gift.from(), "Thanks for the gift! (" + gift.itemName() + ")");
					status = "Sent " + gift.from() + " a thank-you message";
					b.active = false;
				}).textScale(1f));
				x += bw + 4;
			}
			boolean more = Gifts.pending().size() > 1;
			addRenderableWidget(new LobbyButton(x, y, bw, 18, Component.literal(more ? "NEXT GIFT >" : "DONE"), LobbyButton.Style.PANEL, b -> next()).textScale(1f));
		}
	}

	private boolean wearable() {
		return switch (gift.kind()) {
			case OUTFIT, HAT, BACK, EMOTE, PAD -> true;
			default -> false;
		};
	}

	private PlayerSkin previewSkin() {
		PlayerSkin s = switch (gift.kind()) {
			case OUTFIT -> SkinLibrary.preview("gift", "outfit:" + gift.id(), Gear.hatId(), Gear.backId());
			case HAT -> SkinLibrary.preview("gift", null, gift.id(), Gear.backId());
			case BACK -> SkinLibrary.preview("gift", null, Gear.hatId(), gift.id());
			default -> null;
		};
		return s != null ? s : SkinLibrary.lobbySkin().get();
	}

	private void next() {
		Gifts.opened(gift);
		List<Gifts.Pending> p = Gifts.pending();
		if (p.isEmpty()) { onClose(); return; }
		gift = p.getFirst();
		openedAt = -1;
		confetti = null;
		status = "";
		rebuildWidgets();
	}

	@Override
	public void tick() {
		tickCount++;
		if (openedAt >= 0 && tickCount - openedAt == 14) {
			Sfx.win();
			emoteStart = System.currentTimeMillis();
			confetti = new float[100 * 4];
			for (int i = 0; i < 100; i++) {
				confetti[i * 4] = width / 2f;
				confetti[i * 4 + 1] = height / 2f;
				double a = Math.random() * Math.PI * 2, sp = 2 + Math.random() * 4;
				confetti[i * 4 + 2] = (float) (Math.cos(a) * sp);
				confetti[i * 4 + 3] = (float) (Math.sin(a) * sp - 3);
			}
			rebuildWidgets();
		}
		if (confetti != null) for (int i = 0; i < confetti.length / 4; i++) {
			confetti[i * 4] += confetti[i * 4 + 2];
			confetti[i * 4 + 1] += confetti[i * 4 + 3];
			confetti[i * 4 + 3] += 0.2f;
			confetti[i * 4 + 2] *= 0.98f;
		}
	}

	/** Closed before opening it: don't pop up again for a few minutes. */
	public static long snoozedUntil;

	@Override
	public void onClose() {
		if (gift != null && open()) Gifts.opened(gift);
		else snoozedUntil = System.currentTimeMillis() + 300_000;
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		Theme.background(g, width, height, tickCount + partialTick);
		g.fill(0, 0, width, height, 0x90000000);
		// light rays behind the present
		float t = (tickCount + partialTick) * 0.01f;
		int cx = width / 2, cy = height / 2 - 6;
		for (int i = 0; i < 12; i++) {
			double a = t + i * Math.PI / 6;
			for (int r = 20; r < Math.max(width, height); r += 6) {
				int px = cx + (int) (Math.cos(a) * r), py = cy + (int) (Math.sin(a) * r);
				int alpha = Math.max(0, 0x40 - r / 6);
				if (alpha > 0) g.fill(px - 2, py - 2, px + 2, py + 2, (alpha << 24) | (Theme.ACCENT & 0xFFFFFF));
			}
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		if (gift == null) return;
		int cx = width / 2;
		String who = (gift.admin() ? "Admin " : "") + gift.from();
		// who it's from, with their face
		var skin = gift.fromId() == null ? null : SkinFetcher.get(gift.fromId());
		String head = who + " sent you a gift!";
		int hw = font.width(head) * 3 / 2 + (skin != null ? 22 : 0);
		int hx = cx - hw / 2;
		if (skin != null) {
			g.blit(RenderPipelines.GUI_TEXTURED, skin.texture(), hx, 12, 8f, 8f, 16, 16, 8, 8, 64, 64);
			g.blit(RenderPipelines.GUI_TEXTURED, skin.texture(), hx, 12, 40f, 8f, 16, 16, 8, 8, 64, 64);
			hx += 22;
		}
		Theme.bigText(g, font, head, hx, 15, 1.5f, 0xFFFFD54A);
		int left = Gifts.pending().size();
		if (left > 1) g.centeredText(font, left + " gifts to open", cx, 32, Theme.TEXT_DIM);

		if (!open()) {
			drawPresent(g, cx, height / 2 - 4, partialTick);
		} else {
			Shop.Item s = Shop.byKey(gift.kind().name() + ":" + gift.id());
			int c = s == null ? 0xFFFFD54A : s.rarity().color;
			int ty = height - 82;
			Theme.bigCenteredText(g, font, gift.itemName(), cx, ty, 2f, c);
			String sub = (s == null ? "" : s.rarity().label + "  ") + Progression.kindName(gift.kind()).toUpperCase();
			g.centeredText(font, sub, cx, ty + 19, Theme.TEXT);
			if (!wearable()) drawFlat(g, cx, height / 2 - 30);
			String line = !status.isEmpty() ? status : gift.note();
			if (!line.isEmpty()) g.centeredText(font, Theme.trim(font, line, width - 20), cx, height - 22, status.isEmpty() ? Theme.TEXT_DIM : Theme.ACTION);
		}
		if (confetti != null) for (int i = 0; i < confetti.length / 4; i++) {
			int x = (int) confetti[i * 4], y = (int) confetti[i * 4 + 1];
			if (y > height || y < 0) continue;
			g.fill(x, y, x + 2 + (i % 2), y + 2, Progression.hue((i * 0.137f) % 1f) & 0xFFFFFF | 0xE0000000);
		}
	}

	/** A wrapped present that wobbles (and pops open after OPEN). */
	private void drawPresent(GuiGraphicsExtractor g, int cx, int cy, float pt) {
		float t = tickCount + pt;
		float opening = openedAt < 0 ? 0 : Math.min(1f, (t - openedAt) / 14f);
		float wob = openedAt < 0 ? (float) Math.sin(t * 0.35) * (((int) t / 30) % 3 == 0 ? 3f : 0.6f) : (float) Math.sin(t * 2) * 4 * opening;
		int s = 64, x = cx - s / 2 + (int) wob, y = cy - s / 2 + 10;
		int box = 0xFFB06BFF, dark = Theme.shade(box, 0.65f), ribbon = 0xFFFFD54A;
		// box
		Theme.round(g, x, y, s, s - 10, 4, box, dark);
		g.fill(x + s / 2 - 5, y, x + s / 2 + 5, y + s - 10, ribbon);
		// lid (lifts off while opening)
		int lift = (int) (opening * 40);
		int ly = y - 14 - lift;
		Theme.round(g, x - 5, ly, s + 10, 16, 3, Theme.mix(box, 0xFFFFFFFF, 0.15f), box);
		g.fill(x + s / 2 - 5, ly, x + s / 2 + 5, ly + 16, ribbon);
		// bow
		g.fill(x + s / 2 - 14, ly - 8, x + s / 2 - 3, ly, ribbon);
		g.fill(x + s / 2 + 3, ly - 8, x + s / 2 + 14, ly, ribbon);
		g.fill(x + s / 2 - 3, ly - 5, x + s / 2 + 3, ly, Theme.shade(ribbon, 0.8f));
		if (opening > 0) { // light bursting out
			int a = (int) (0xC0 * opening);
			g.fillGradient(x + 4, y - 30, x + s - 4, y + 4, (a << 24) | 0xFFF2B0, 0x00FFF2B0);
		}
	}

	/** Banners, frames, effects, titles, colours, themes: a flat picture of the item. */
	private void drawFlat(GuiGraphicsExtractor g, int cx, int cy) {
		switch (gift.kind()) {
			case BANNER -> ProfileArt.banner(g, cx - 80, cy - 20, 160, 40, gift.id());
			case FRAME -> {
				var me = SkinFetcher.get(minecraft.getUser().getProfileId());
				if (me != null) g.blit(RenderPipelines.GUI_TEXTURED, me.texture(), cx - 24, cy - 24, 8f, 8f, 48, 48, 8, 8, 64, 64);
				else g.fill(cx - 24, cy - 24, cx + 24, cy + 24, 0xFF3A3360);
				ProfileArt.frame(g, cx - 24, cy - 24, 48, gift.id());
			}
			case EFFECT -> {
				Theme.round(g, cx - 80, cy - 34, 160, 68, 8, 0xFF141020, 0xFF0A0814);
				ProfileArt.effect(g, cx - 78, cy - 32, 156, 64, gift.id());
			}
			case TITLE -> Theme.bigCenteredText(g, font, gift.itemName(), cx, cy - 8, 2f, 0xFFFFD54A);
			case TAG -> Theme.bigCenteredText(g, font, minecraft.getUser().getName(), cx, cy - 8, 2f, Progression.color(Progression.TAGS, gift.id()));
			default -> Theme.bigCenteredText(g, font, "★", cx, cy - 12, 3f, 0xFFFFD54A);
		}
	}
}
