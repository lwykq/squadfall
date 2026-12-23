package dev.squadlobby.client.screen;

import dev.squadlobby.client.Progression;
import dev.squadlobby.client.ui.LobbyButton;
import dev.squadlobby.client.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * The free Squadfall Pass: your level and XP, today's 3 challenges, and every reward level by level
 * (emotes, outfits, titles, banners, colours, lobby themes). Everything unlocks just by playing.
 */
public class LevelScreen extends Screen {
	private final Screen parent;
	private int tickCount;
	private int page = -1;
	private int hoverRow;
	private static int leftTab; // 0 daily, 1 weekly, 2 goals, 3 friends ranking

	public LevelScreen(Screen parent) {
		super(Component.literal("Squadfall Pass"));
		this.parent = parent;
	}

	private int colW() { return (width - 48) / 2; }
	private int rowH() { return 24; }
	private int rows() { return Math.max(3, (height - 32 - 34 - 34) / rowH()); }
	private int pages() { return (Progression.MAX_LEVEL + rows() - 1) / rows(); }

	@Override
	protected void init() {
		if (page < 0) page = (Progression.level() - 1) / rows(); // open on the page with your next rewards
		page = Math.max(0, Math.min(page, pages() - 1));
		int x = 24 + colW() + 8;
		int by = height - 30;
		addRenderableWidget(new LobbyButton(16, by, 70, 18, Component.literal("< BACK"), LobbyButton.Style.PANEL, b -> onClose()));
		addRenderableWidget(new LobbyButton(90, by, 60, 18, Component.literal("PROFILE"), LobbyButton.Style.PANEL,
			b -> minecraft.gui.setScreen(new ProfileScreen(this, null))));
		addRenderableWidget(new LobbyButton(154, by, 50, 18, Component.literal("SHOP"), LobbyButton.Style.ACTION,
			b -> minecraft.gui.setScreen(new ShopScreen(this))).textScale(1f));
		String[] tabs = {"DAILY", "WEEKLY", "GOALS", "RANKS"};
		int tx = 22;
		for (int i = 0; i < tabs.length; i++) {
			int t = i, tw = font.width(tabs[i]) + 8;
			addRenderableWidget(new LobbyButton(tx, 78, tw, 13, Component.literal(tabs[i]), LobbyButton.Style.TAB, b -> { leftTab = t; rebuildWidgets(); }).selected(leftTab == i))
				.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(switch (i) {
					case 0 -> "Today's 3 challenges";
					case 1 -> "This week's 3 bigger challenges";
					case 2 -> "Lifetime goals: every tier gives XP and coins";
					default -> "This week's XP: you and your friends";
				})));
			tx += tw + 2;
		}
		if (Progression.spinReady()) {
			addRenderableWidget(new LobbyButton(24 + colW() - 16 - 44, 40, 44, 14, Component.literal("★ SPIN"), LobbyButton.Style.ACTION,
				b -> minecraft.gui.setScreen(new SpinScreen(this))).textScale(1f)).setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Your free daily spin is ready!")));
		}
		if (leftTab == 3) for (String n : dev.squadlobby.client.party.Social.people()) dev.squadlobby.client.party.PartyClient.watch(n);
		LobbyButton prev = addRenderableWidget(new LobbyButton(x, by, 24, 18, Component.literal("<"), LobbyButton.Style.PANEL, b -> { page--; rebuildWidgets(); }));
		LobbyButton next = addRenderableWidget(new LobbyButton(x + 28, by, 24, 18, Component.literal(">"), LobbyButton.Style.PANEL, b -> { page++; rebuildWidgets(); }));
		addRenderableWidget(new LobbyButton(x + 56, by, 60, 18, Component.literal("MY TIER"), LobbyButton.Style.PANEL, b -> {
			page = (Progression.level() - 1) / rows();
			rebuildWidgets();
		}));
		prev.active = page > 0;
		next.active = page < pages() - 1;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (sy < 0 && page < pages() - 1) { page++; rebuildWidgets(); }
		else if (sy > 0 && page > 0) { page--; rebuildWidgets(); }
		return true;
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
		Theme.panel(g, 16, 32, colW(), height - 32 - 38, false);
		Theme.panel(g, 24 + colW() + 2, 32, colW() + 6, height - 32 - 38, false);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		Theme.bigText(g, font, "SQUADFALL PASS", 16, 10, 2f, Theme.TEXT);
		String coins = "◆ " + Progression.coins() + " coins";
		g.text(font, coins, width - 16 - font.width(coins), 16, 0xFFFFD54A, true);
		int freeX = 16 + font.width("SQUADFALL PASS") * 2 + 10;
		if (freeX + font.width("Free  •  play to unlock everything") + 8 < width - 16 - font.width(coins)) g.text(font, "Free  •  play to unlock everything", freeX, 16, Theme.TEXT_DIM, false);
		int lvl = Progression.level();
		int x = 24, w = colW() - 16;

		// level badge + XP bar
		Theme.round(g, x, 40, 42, 30, 6, Theme.ACCENT, Theme.shade(Theme.ACCENT, 0.6f));
		Theme.bigCenteredText(g, font, Integer.toString(lvl), x + 21, 47, 2f, Theme.TEXT_DARK);
		g.text(font, lvl >= Progression.MAX_LEVEL ? "MAX LEVEL!" : "Level " + lvl + "  →  " + (lvl + 1), x + 50, 42, Theme.TEXT, true);
		int barW = w - 50, into = Progression.xpIntoLevel();
		Theme.round(g, x + 50, 54, barW, 8, 3, 0x60000000, 0x60000000);
		int fill = (int) (barW * (into / (float) Progression.XP_PER_LEVEL));
		if (fill > 3) Theme.round(g, x + 50, 54, fill, 8, 3, Theme.ACTION, Theme.ACTION_DARK);
		g.text(font, into + " / " + Progression.XP_PER_LEVEL + " XP", x + 50, 64, Theme.TEXT_DIM, false);

		int y = 96;
		if (leftTab == 2) { drawGoals(g, x, y, w); drawPass(g, mouseX, mouseY, lvl); return; }
		if (leftTab == 3) { drawRanks(g, x, y, w); drawPass(g, mouseX, mouseY, lvl); return; }
		// daily / weekly challenges
		List<Progression.Challenge> daily = leftTab == 1 ? Progression.weekly() : Progression.daily();
		for (Progression.Challenge c : daily) {
			boolean done = Progression.done(c);
			int p = Progression.progress(c);
			Theme.round(g, x - 4, y - 3, w + 8, 30, 5, done ? 0x5030A040 : 0x40000000, done ? 0x5030A040 : 0x40000000);
			String reward = "+" + c.xp() + " XP  ◆" + c.coins();
			g.text(font, Theme.trim(font, (done ? "✔ " : "") + c.text(), w - font.width(reward) - 6), x, y, done ? Theme.ACTION : Theme.TEXT, false);
			g.text(font, reward, x + w - font.width(reward), y, 0xFFFFD54A, false);
			int bw = w - 40;
			Theme.round(g, x, y + 13, bw, 6, 2, 0x70000000, 0x70000000);
			int f = (int) (bw * (p / (float) c.goal()));
			if (f > 2) Theme.round(g, x, y + 13, f, 6, 2, done ? Theme.ACTION : Theme.ACCENT, done ? Theme.ACTION_DARK : Theme.shade(Theme.ACCENT, 0.7f));
			g.text(font, p + "/" + c.goal(), x + bw + 4, y + 12, Theme.TEXT_DIM, false);
			y += 34;
		}
		// the other ways to level up
		String[] more = {
			"Every " + Progression.PLAY_CHUNK_MINUTES + " min in a game: +" + Progression.PLAY_CHUNK_XP + " XP (+50% with a squadmate)  -  next in " + Progression.minutesToPlayReward() + " min",
			"First game each day: +300 XP",
			"Daily login streak: day " + Math.max(1, Progression.loginStreak()) + " (bigger rewards up to day 7)",
			"Every level: +100 coins (+500 every 10th)",
		};
		for (String m : more) {
			if (y + 10 > height - 40) break;
			g.text(font, Theme.trim(font, "• " + m, w), x, y, Theme.TEXT_DIM, false);
			y += 10;
		}

		drawPass(g, mouseX, mouseY, lvl);
	}

	/** Lifetime goals: one row each, with the next tier's progress and reward. */
	private void drawGoals(GuiGraphicsExtractor g, int x, int y, int w) {
		for (Progression.Goal goal : Progression.GOALS) {
			if (y + 22 > height - 40) break;
			boolean done = goal.complete();
			int next = goal.next(), value = Math.min(goal.value(), next);
			Theme.round(g, x - 4, y - 2, w + 8, 22, 4, done ? 0x5030A040 : 0x40000000, done ? 0x5030A040 : 0x40000000);
			String reward = done ? "DONE" : "+" + goal.tierXp() + " XP" + (goal.tierCoins() > 0 ? " ◆" + goal.tierCoins() : "");
			String text = String.format(goal.text(), next).replaceAll("\\b1 (\\w+)s\\b", "1 $1"); // "1 hours" -> "1 hour"
			g.text(font, Theme.trim(font, text, w - font.width(reward) - 6), x, y, done ? Theme.ACTION : Theme.TEXT, false);
			g.text(font, reward, x + w - font.width(reward), y, 0xFFFFD54A, false);
			int bw = w - 46;
			Theme.round(g, x, y + 11, bw, 5, 2, 0x70000000, 0x70000000);
			int f = done ? bw : (int) (bw * (value / (float) Math.max(1, next)));
			if (f > 2) Theme.round(g, x, y + 11, f, 5, 2, done ? Theme.ACTION : Theme.ACCENT, done ? Theme.ACTION_DARK : Theme.shade(Theme.ACCENT, 0.7f));
			g.text(font, Theme.trim(font, value + "/" + next, 44), x + bw + 4, y + 9, Theme.TEXT_DIM, false);
			y += 24;
		}
	}

	/** This week's XP: you and everyone you know (from their last status), best first. */
	private void drawRanks(GuiGraphicsExtractor g, int x, int y, int w) {
		record Row(String name, int xp, int level) {}
		List<Row> rows = new java.util.ArrayList<>();
		String me = minecraft.getUser().getName();
		rows.add(new Row(me, Progression.weekXp(), Progression.level()));
		for (String n : dev.squadlobby.client.party.Social.people()) {
			int xp = dev.squadlobby.client.party.PartyClient.weekXpOf(n);
			if (xp >= 0) rows.add(new Row(n, xp, dev.squadlobby.client.party.PartyClient.lastLevelOf(n)));
		}
		rows.sort((a, b) -> Integer.compare(b.xp(), a.xp()));
		g.text(font, "XP THIS WEEK", x, y - 2, Theme.TEXT_DIM, false);
		y += 10;
		for (int i = 0; i < rows.size(); i++) {
			if (y + 14 > height - 40) break;
			Row r = rows.get(i);
			boolean you = r.name().equals(me);
			Theme.round(g, x - 4, y - 1, w + 8, 14, 3, you ? 0x60000000 | (Theme.ACCENT & 0xFFFFFF) : 0x40000000, you ? 0x60000000 | (Theme.ACCENT & 0xFFFFFF) : 0x40000000);
			int medal = i == 0 ? 0xFFFFD54A : i == 1 ? 0xFFD0D8E4 : i == 2 ? 0xFFC87A3A : Theme.TEXT_DIM;
			g.text(font, "#" + (i + 1), x, y + 2, medal, false);
			java.util.UUID id = you ? minecraft.getUser().getProfileId() : dev.squadlobby.client.party.PartyClient.uuidOf(r.name());
			var skin = id == null ? null : dev.squadlobby.client.skins.SkinFetcher.get(id);
			if (skin != null) {
				g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, skin.texture(), x + 22, y + 1, 8f, 8f, 10, 10, 8, 8, 64, 64);
				g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, skin.texture(), x + 22, y + 1, 40f, 8f, 10, 10, 8, 8, 64, 64);
			} else g.fill(x + 22, y + 1, x + 32, y + 11, 0xFF3A3360);
			String xp = r.xp() + " XP";
			g.text(font, Theme.trim(font, r.name() + (r.level() > 0 ? "  LV " + r.level() : ""), w - 40 - font.width(xp)), x + 36, y + 2, you ? Theme.TEXT : 0xFFE0DCF8, false);
			g.text(font, xp, x + w - font.width(xp), y + 2, 0xFFFFD54A, false);
			y += 16;
		}
		if (rows.size() == 1 && y + 30 < height - 40)
			g.textWithWordWrap(font, Component.literal("Your friends show up here once they've played this week (they need Squadfall and \"Show my level\" on)."), x, y + 4, w, Theme.TEXT_DIM, false);
	}

	private void drawPass(GuiGraphicsExtractor g, int mouseX, int mouseY, int lvl) {
		// the pass: one row per level
		int px = 24 + colW() + 10, pw = colW() - 10;
		g.text(font, "REWARDS  " + (page * rows() + 1) + "-" + Math.min(Progression.MAX_LEVEL, (page + 1) * rows()), px, 38, Theme.ACCENT, true);
		int ry = 50;
		for (int i = 0; i < rows(); i++) {
			int level = page * rows() + i + 1;
			if (level > Progression.MAX_LEVEL) break;
			List<Progression.Reward> rs = Progression.rewardsAt(level);
			boolean got = level <= lvl, current = level == lvl + 1;
			int bg = got ? 0x5030A040 : current ? 0x60000000 | (Theme.ACCENT & 0xFFFFFF) : 0x40000000;
			Theme.round(g, px, ry, pw, rowH() - 3, 4, bg, bg);
			if (current) Theme.roundOutline(g, px, ry, pw, rowH() - 3, 4, Theme.ACCENT);
			Theme.round(g, px + 3, ry + 3, 24, rowH() - 9, 4, got ? Theme.ACTION : 0xFF3A3360, got ? Theme.ACTION_DARK : 0xFF241F40);
			g.centeredText(font, Integer.toString(level), px + 15, ry + 7, got ? Theme.TEXT_DARK : Theme.TEXT);
			String line;
			if (rs.isEmpty()) line = "◆ " + Progression.levelCoins(level) + " coins";
			else {
				StringBuilder sb = new StringBuilder("◆" + Progression.levelCoins(level) + "  ");
				boolean first = true;
				for (Progression.Reward r : rs) {
					if (!first) sb.append("  •  ");
					first = false;
					sb.append(r.kindName()).append(": ").append(r.name());
				}
				line = sb.toString();
			}
			int col = got ? Theme.TEXT : rs.isEmpty() ? Theme.TEXT_DIM : 0xFFFFE9A8;
			String tag = got ? "✔" : current ? "NEXT" : "";
			g.text(font, Theme.trim(font, line, pw - 40 - (tag.isEmpty() ? 0 : font.width(tag) + 4)), px + 32, ry + 7, col, false);
			if (!tag.isEmpty()) g.text(font, tag, px + pw - font.width(tag) - 5, ry + 7, got ? Theme.ACTION : Theme.ACCENT, false);
			if (mouseX >= px && mouseX < px + pw && mouseY >= ry && mouseY < ry + rowH() - 3 && !rs.isEmpty()) hoverRow = level;
			ry += rowH();
		}
		if (hoverRow > 0) { // full list of what that level gives
			List<Progression.Reward> rs = Progression.rewardsAt(hoverRow);
			int bw = 0;
			for (Progression.Reward r : rs) bw = Math.max(bw, font.width(r.kindName() + ": " + r.name()));
			bw += 12;
			int bh = 14 + rs.size() * 10;
			int bx = Math.min(mouseX + 8, width - bw - 4), by2 = Math.min(mouseY + 8, height - bh - 4);
			Theme.round(g, bx, by2, bw, bh, 5, 0xF0101018, 0xF0101018);
			Theme.roundOutline(g, bx, by2, bw, bh, 5, Theme.ACCENT);
			g.text(font, "LEVEL " + hoverRow, bx + 6, by2 + 4, Theme.ACCENT, false);
			for (int i = 0; i < rs.size(); i++) g.text(font, rs.get(i).kindName() + ": " + rs.get(i).name(), bx + 6, by2 + 14 + i * 10, Theme.TEXT, false);
		}
		hoverRow = 0;
		String msg = dev.squadlobby.client.party.PartyClient.message();
		if (!msg.isEmpty()) g.centeredText(font, Theme.trim(font, msg, width - 40), width / 2, 24, Theme.ACTION);
	}
}
