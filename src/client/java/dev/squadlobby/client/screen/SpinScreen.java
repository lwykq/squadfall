package dev.squadlobby.client.screen;

import dev.squadlobby.client.Progression;
import dev.squadlobby.client.Sfx;
import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * The free daily spin: 8 prizes in a ring, a light races round and slows down until it stops on yours
 * (coins, XP, a mystery shop item, or the jackpot). One spin a day.
 */
public class SpinScreen extends Screen {
	private final Screen parent;
	private int tickCount;
	private int target = -1;       // the prize we're landing on
	private int[] stepAt;          // tick when the light moves to each step
	private int startTick;
	private int lit = 0;           // tile that's lit right now
	private boolean done;
	private String result = "";
	private float[] confetti;

	public SpinScreen(Screen parent) {
		super(Component.literal("Daily Spin"));
		this.parent = parent;
		int pending = Progression.pendingSpin();
		if (pending >= 0) { // the game closed during a spin last time: here's that prize
			target = pending;
			lit = pending;
			done = true;
			result = Progression.claim(pending);
		}
	}

	private int cx() { return width / 2; }
	private int cy() { return 40 + (height - 40 - 34) / 2; }
	/** The prizes sit on an oval: wide, so the tiles never touch and the middle stays free. */
	private int rx() { return Math.max(110, Math.min(width / 2 - 46, 170)); }
	private int ry() { return Math.max(56, (height - 40 - 34) / 2 - 16); }

	@Override
	protected void init() {
		boolean spinning = target >= 0 && !done;
		if (!spinning && !done) {
			LobbyButton spin = addRenderableWidget(new LobbyButton(cx() - 34, cy() - 12, 68, 24, Component.literal(Progression.spinReady() ? "SPIN!" : "TOMORROW"),
				LobbyButton.Style.ACTION, b -> start()).textScale(Progression.spinReady() ? 1.5f : 1f));
			spin.active = Progression.spinReady();
		}
		if (done) {
			addRenderableWidget(new LobbyButton(cx() - 40, cy() + 14, 80, 16, Component.literal("NICE!"), LobbyButton.Style.ACTION, b -> onClose()).textScale(1f));
		}
		addRenderableWidget(new LobbyButton(12, height - 26, 70, 18, Component.literal("< BACK"), LobbyButton.Style.PANEL, b -> onClose())).active = !spinning;
		addRenderableWidget(new LobbyButton(86, height - 26, 50, 18, Component.literal("SHOP"), LobbyButton.Style.PANEL, b -> minecraft.gui.setScreen(new ShopScreen(this)))).active = !spinning;
	}

	private void start() {
		if (!Progression.spinReady() || target >= 0) return;
		target = Progression.spin();
		// 3 full laps, then on to the prize; each step a little slower than the last
		int steps = 8 * 3 + ((target - lit) % 8 + 8) % 8;
		stepAt = new int[steps];
		float t = 0;
		for (int i = 0; i < steps; i++) {
			float p = i / (float) steps;
			t += 1.2f + 9f * p * p * p;
			stepAt[i] = Math.round(t);
		}
		startTick = tickCount;
		rebuildWidgets();
	}

	@Override
	public void tick() {
		tickCount++;
		if (target >= 0 && !done && stepAt != null) {
			int el = tickCount - startTick;
			for (int i = 0; i < stepAt.length; i++) {
				if (stepAt[i] == el) {
					lit = (lit + 1) % 8;
					Sfx.tick(0.8f + 0.8f * (i / (float) stepAt.length));
				}
			}
			if (el == stepAt[stepAt.length - 1] + 12) {
				done = true;
				result = Progression.claim(target);
				Sfx.win();
				confetti = new float[60 * 4];
				for (int i = 0; i < 60; i++) {
					confetti[i * 4] = cx();
					confetti[i * 4 + 1] = cy();
					double a = Math.random() * Math.PI * 2, sp = 1.5 + Math.random() * 3.5;
					confetti[i * 4 + 2] = (float) (Math.cos(a) * sp);
					confetti[i * 4 + 3] = (float) (Math.sin(a) * sp - 2);
				}
				rebuildWidgets();
			}
		}
		if (confetti != null) for (int i = 0; i < confetti.length / 4; i++) {
			confetti[i * 4] += confetti[i * 4 + 2];
			confetti[i * 4 + 1] += confetti[i * 4 + 3];
			confetti[i * 4 + 3] += 0.18f;
			confetti[i * 4 + 2] *= 0.98f;
		}
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return target < 0 || done; // let it finish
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
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		Theme.bigText(g, font, "DAILY SPIN", 12, 10, 2f, Theme.TEXT);
		String coins = "◆ " + Progression.coins();
		g.text(font, coins, width - 12 - font.width(coins), 16, 0xFFFFD54A, true);
		String sub = Progression.spinReady() ? "One free spin every day" : "Next free spin in " + untilTomorrow();
		g.text(font, sub, 16 + font.width("DAILY SPIN") * 2 + 10, 16, Theme.TEXT_DIM, false);

		int rx = rx(), ry = ry();
		int tw = 60, th = 28;
		// the ring behind the tiles
		for (int i = 0; i < 72; i++) {
			double a = i * Math.PI * 2 / 72;
			int px = cx() + (int) (Math.cos(a) * rx), py = cy() + (int) (Math.sin(a) * ry);
			g.fill(px - 1, py - 1, px + 1, py + 1, (Theme.ACCENT & 0xFFFFFF) | 0x50000000);
		}
		for (int i = 0; i < 8; i++) {
			Progression.Prize p = Progression.PRIZES[i];
			double a = -Math.PI / 2 + i * Math.PI * 2 / 8;
			int x = cx() + (int) (Math.cos(a) * rx) - tw / 2, y = cy() + (int) (Math.sin(a) * ry) - th / 2;
			boolean on = i == lit && (target >= 0 || Progression.spinReady() && (tickCount / 8) % 8 == i);
			boolean win = done && i == target;
			int c = p.color();
			float pulse = win ? 0.5f + 0.5f * (float) Math.sin(tickCount * 0.5f) : 0;
			Theme.round(g, x - (on || win ? 2 : 0), y - (on || win ? 2 : 0), tw + (on || win ? 4 : 0), th + (on || win ? 4 : 0), 6,
				on || win ? Theme.mix(c, 0xFFFFFFFF, 0.25f + pulse * 0.3f) : (c & 0xFFFFFF) | 0x60000000,
				on || win ? Theme.shade(c, 0.75f) : (c & 0xFFFFFF) | 0x30000000);
			Theme.roundOutline(g, x, y, tw, th, 6, (c & 0xFFFFFF) | 0xE0000000);
			String[] words = p.label().split(" ", 2);
			int textCol = on || win ? Theme.TEXT_DARK : Theme.TEXT;
			if (words.length == 2) {
				g.centeredText(font, words[0], x + tw / 2, y + 5, textCol);
				g.centeredText(font, words[1], x + tw / 2, y + 16, on || win ? Theme.TEXT_DARK : 0xFFE0DCF8);
			} else g.centeredText(font, p.label(), x + tw / 2, y + 11, textCol);
		}
		if (done) {
			Theme.bigCenteredText(g, font, "YOU WON", cx(), cy() - 30, 1.5f, 0xFFFFD54A);
			g.centeredText(font, Theme.trim(font, result, rx + 20), cx(), cy() - 2, Theme.TEXT);
		} else if (target >= 0) {
			Theme.bigCenteredText(g, font, "...", cx(), cy() - 6, 2f, Theme.TEXT);
		} else if (!Progression.spinReady()) {
			g.centeredText(font, "Come back tomorrow", cx(), cy() + 18, Theme.TEXT_DIM);
		}
		if (confetti != null) for (int i = 0; i < confetti.length / 4; i++) {
			int x = (int) confetti[i * 4], y = (int) confetti[i * 4 + 1];
			if (y > height) continue;
			g.fill(x, y, x + 2 + (i % 2), y + 2, Progression.hue((i * 0.137f) % 1f) & 0xFFFFFF | 0xE0000000);
		}
		g.text(font, Theme.trim(font, "Prizes: coins, XP, a mystery shop item, or the 1000 coin jackpot", width - 158), 146, height - 21, Theme.TEXT_DIM, false);
	}

	private static String untilTomorrow() {
		Duration d = Duration.between(LocalDateTime.now(), LocalDate.now().plusDays(1).atStartOfDay());
		return d.toHours() + "h " + d.toMinutesPart() + "m";
	}
}
