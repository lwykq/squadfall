package dev.squadlobby.client.ui;

import dev.squadlobby.client.LobbyConfig;
import dev.squadlobby.client.Progression;
import dev.squadlobby.client.party.PartyClient;
import dev.squadlobby.client.skins.SkinFetcher;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * Squadfall on your game screen (top-left): your squad and where everyone is, who's ready when the leader
 * picked a mode, the next playtime reward, unread alerts, and a big countdown when the squad drops in.
 * Turn it off in Esc > SQUADFALL > SETTINGS.
 */
public final class SquadHud {
	private SquadHud() {}

	public static boolean enabled() { return !"0".equals(LobbyConfig.get("squadHud", "1")); }
	public static void toggle() { LobbyConfig.set("squadHud", enabled() ? "0" : "1"); }

	private static int lastBeep = -1;

	/** Countdown beeps while you're in a game (the lobby beeps on its own). */
	public static void tick(Minecraft mc) {
		if (mc.level == null) { lastBeep = -1; return; }
		long ms = PartyClient.countdownMillis();
		int secs = ms < 0 ? -1 : (int) (ms / 1000) + 1;
		if (secs >= 0 && secs != lastBeep && secs <= 3) dev.squadlobby.client.Sfx.countdown(secs);
		lastBeep = secs;
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		Font font = mc.font;
		int sw = g.guiWidth();
		PartyClient.State s = PartyClient.state();

		// the drop countdown, big in the middle
		long ms = PartyClient.countdownMillis();
		if (ms >= 0 && s.inSquad()) {
			String label = "SQUAD DROPS IN " + ((int) (ms / 1000) + 1);
			Theme.bigCenteredText(g, font, label, sw / 2, g.guiHeight() / 4, 2f, Theme.ACTION);
			String where = s.party().launchName().isEmpty() ? s.party().launchIp() : s.party().launchName();
			if (!where.isEmpty()) g.centeredText(font, "to " + where, sw / 2, g.guiHeight() / 4 + 20, Theme.TEXT);
		}
		if (!enabled() || mc.gui.screen() != null && !(mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)) return;

		int x = 4, y = 4, w = 132;
		int lines = 1; // your level
		boolean squad = s.inSquad();
		if (squad) lines += 1 + s.party().members().size();
		boolean mode = squad && !s.party().modeIp().isEmpty();
		if (mode) lines++;
		int unread = Notify.unread();
		if (unread > 0) lines++;
		lines++; // playtime reward
		int h = lines * 10 + 6;
		Theme.round(g, x, y, w, h, 5, 0x90100C1C, 0x90080610);
		int ty = y + 4;
		// your level and how close the next one is
		int lvl = Progression.level();
		String lv = lvl >= Progression.MAX_LEVEL ? "MAX" : "LV " + lvl;
		g.text(font, lv, x + 4, ty, 0xFFFFD54A, true);
		int bx = x + 8 + font.width(lv), bw = w - (bx - x) - 6;
		g.fill(bx, ty + 3, bx + bw, ty + 6, 0x90000000);
		g.fill(bx, ty + 3, bx + (int) (bw * (Progression.xpIntoLevel() / (float) Progression.XP_PER_LEVEL)), ty + 6, Theme.ACTION);
		ty += 10;
		if (squad) {
			g.text(font, "SQUAD " + s.party().members().size() + "/" + s.party().maxSize(), x + 4, ty, Theme.ACCENT, true);
			int ready = s.readyCount();
			if (mode) {
				String r = ready + "/" + s.party().members().size() + " READY";
				g.text(font, r, x + w - font.width(r) - 4, ty, ready == s.party().members().size() ? Theme.ACTION : Theme.TEXT_DIM, false);
			}
			ty += 10;
			String here = PartyClient.currentServer();
			for (PartyClient.Member m : s.party().members()) {
				boolean you = m.uuid().equals(s.you());
				String srv = you ? here : PartyClient.serverOf(m.uuid());
				int dot = !m.online() ? 0xFF777777 : !m.inGame() ? 0xFF7CD4FF : !here.isEmpty() && here.equalsIgnoreCase(srv) || you ? Theme.ACTION : 0xFFFFB347;
				var skin = SkinFetcher.get(m.uuid());
				if (skin != null) {
					g.blit(RenderPipelines.GUI_TEXTURED, skin.texture(), x + 4, ty, 8f, 8f, 8, 8, 8, 8, 64, 64);
					g.blit(RenderPipelines.GUI_TEXTURED, skin.texture(), x + 4, ty, 40f, 8f, 8, 8, 8, 8, 64, 64);
				} else {
					g.fill(x + 4, ty, x + 12, ty + 8, 0xFF3A3360);
				}
				g.fill(x + 10, ty + 6, x + 13, ty + 9, 0xFF000000);
				g.fill(x + 11, ty + 7, x + 13, ty + 9, dot);
				boolean lead = m.uuid().equals(s.party().leader());
				String name = (lead ? "♛ " : "") + m.name() + (you ? " (you)" : "");
				g.text(font, Theme.trim(font, name, w - 30), x + 16, ty, you ? Theme.TEXT : 0xFFE0DCF8, false);
				if (mode && m.ready()) g.text(font, "✔", x + w - 10, ty, Theme.ACTION, false);
				ty += 10;
			}
			if (mode) {
				String where = s.party().modeName().isEmpty() ? s.party().modeIp() : s.party().modeName();
				g.text(font, Theme.trim(font, "Next: " + where, w - 8), x + 4, ty, 0xFFFFD54A, false);
				ty += 10;
			}
		}
		int mins = Progression.minutesToPlayReward();
		g.text(font, Theme.trim(font, "+" + Progression.PLAY_CHUNK_XP + " XP in " + mins + " min" + (PartyClient.squadmateHere() ? " (+50%)" : ""), w - 8), x + 4, ty, Theme.TEXT_DIM, false);
		ty += 10;
		if (unread > 0) {
			g.text(font, Theme.trim(font, unread + " new alert" + (unread == 1 ? "" : "s") + " - Esc > SQUADFALL", w - 8), x + 4, ty, Notify.Kind.MESSAGE.color, false);
		}
	}
}
