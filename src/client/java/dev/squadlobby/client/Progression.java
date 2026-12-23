package dev.squadlobby.client;

import dev.squadlobby.client.party.PartyClient;
import dev.squadlobby.client.ui.Notify;

import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Levels, XP, coins, challenges and the free Squadfall Pass, saved on your computer.
 * XP comes from: daily and weekly challenges, every 15 minutes you play in a game (more with your squad),
 * your first game each day, a daily login streak, and doing things (emotes, chatting, readying up, dropping in).
 * Every level unlocks something and gives coins to spend in the item shop.
 */
public final class Progression {
	private Progression() {}

	public static final int XP_PER_LEVEL = 500, MAX_LEVEL = 100;
	/** Items with this "level" aren't in the pass: they're sold in the item shop. */
	public static final int SHOP = 1000;

	public record Challenge(String id, String text, String event, int goal, int xp, int coins) {}

	private static final Challenge[] POOL = {
		new Challenge("emote5", "Do 5 emotes", "emote", 5, 250, 40),
		new Challenge("emote15", "Do 15 emotes", "emote", 15, 450, 50),
		new Challenge("chat5", "Send 5 messages", "message", 5, 250, 40),
		new Challenge("drop1", "Drop in with your squad", "squaddrop", 1, 600, 60),
		new Challenge("drop2", "Drop into a game 2 times", "drop", 2, 400, 50),
		new Challenge("play15", "Play for 15 minutes", "minute", 15, 500, 50),
		new Challenge("play30", "Play for 30 minutes", "minute", 30, 800, 70),
		new Challenge("squad1", "Squad up with a friend", "squadmate", 1, 400, 50),
		new Challenge("react5", "Send 5 reactions", "react", 5, 250, 40),
		new Challenge("skin1", "Equip a skin or outfit in the Locker", "skin", 1, 200, 30),
		new Challenge("ready3", "Ready up 3 times", "ready", 3, 300, 40),
		new Challenge("dm3", "Message 3 friends", "dm", 3, 350, 40),
		new Challenge("photo1", "Take a squad photo (PHOTO button)", "photo", 1, 200, 30),
		new Challenge("lobby10", "Hang out in the lobby for 10 minutes", "lobbyminute", 10, 300, 40),
		new Challenge("world1", "Ready up for a world", "world", 1, 300, 40),
		new Challenge("profile1", "Customize your profile", "profile", 1, 200, 30),
		new Challenge("game2", "Join 2 games", "game", 2, 350, 40),
		new Challenge("shop1", "Check out the item shop", "shopvisit", 1, 150, 30),
		new Challenge("gear1", "Wear a hat or back item", "gear", 1, 200, 30),
	};

	/** Bigger challenges that last all week. */
	private static final Challenge[] WEEKLY = {
		new Challenge("wplay120", "Play for 2 hours", "minute", 120, 2500, 250),
		new Challenge("wdrop10", "Drop into 10 games", "drop", 10, 2000, 200),
		new Challenge("wsquad5", "Drop in with your squad 5 times", "squaddrop", 5, 2500, 250),
		new Challenge("wemote60", "Do 60 emotes", "emote", 60, 1500, 150),
		new Challenge("wdm20", "Send 20 private messages", "dm", 20, 1500, 150),
		new Challenge("wready15", "Ready up 15 times", "ready", 15, 1500, 150),
		new Challenge("wdaily9", "Finish 9 daily challenges", "dailydone", 9, 3000, 300),
		new Challenge("wgame8", "Join 8 games", "game", 8, 2000, 200),
		new Challenge("wlobby60", "Hang out in the lobby for 60 minutes", "lobbyminute", 60, 1500, 150),
	};

	/** XP for doing things (on top of challenges), with a daily cap so it can't be farmed endlessly. */
	private static int baseXp(String event) {
		return switch (event) {
			case "emote" -> 10;
			case "message", "dm" -> 5;
			case "react" -> 5;
			case "drop" -> 100;
			case "squaddrop" -> 150;
			case "minute" -> 20;
			case "lobbyminute" -> 5;
			case "squadmate" -> 50;
			case "ready" -> 15;
			case "game" -> 40;
			default -> 0;
		};
	}

	private static final int DAILY_EVENT_CAP = 1000;

	/** Every 15 minutes in a game: this much XP (+50% with a squadmate in the same game) and some coins. */
	public static final int PLAY_CHUNK_MINUTES = 15, PLAY_CHUNK_XP = 150, PLAY_CHUNK_COINS = 20;

	// ---------------------------------------------------------------- state

	public static int xp() { return parse(LobbyConfig.get("xp", "0")); }
	public static int level() { return Math.min(MAX_LEVEL, xp() / XP_PER_LEVEL + 1); }
	public static int xpIntoLevel() { return level() >= MAX_LEVEL ? XP_PER_LEVEL : xp() % XP_PER_LEVEL; }

	static int parse(String s) {
		try { return Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return 0; }
	}

	private static String today() { return LocalDate.now().toString(); }

	private static String thisWeek() {
		LocalDate d = LocalDate.now();
		return d.get(IsoFields.WEEK_BASED_YEAR) + "-W" + d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
	}

	/** Today's 3 challenges (the same all day, new ones tomorrow). */
	public static List<Challenge> daily() {
		return pick(POOL, today().hashCode() * 31L + 7, 3);
	}

	/** This week's 3 challenges (new ones every Monday). */
	public static List<Challenge> weekly() {
		return pick(WEEKLY, thisWeek().hashCode() * 17L + 3, 3);
	}

	private static List<Challenge> pick(Challenge[] from, long seed, int n) {
		Random r = new Random(seed);
		List<Challenge> pool = new ArrayList<>(List.of(from));
		List<Challenge> out = new ArrayList<>();
		for (int i = 0; i < n && !pool.isEmpty(); i++) out.add(pool.remove(r.nextInt(pool.size())));
		return out;
	}

	private static void rollDay() {
		if (!today().equals(LobbyConfig.get("challengeDay", ""))) {
			LobbyConfig.set("challengeDay", today());
			for (Challenge c : POOL) { LobbyConfig.set("ch." + c.id, null); LobbyConfig.set("chDone." + c.id, null); }
			LobbyConfig.set("eventXpToday", "0");
		}
		if (!thisWeek().equals(LobbyConfig.get("challengeWeek", ""))) {
			LobbyConfig.set("challengeWeek", thisWeek());
			for (Challenge c : WEEKLY) { LobbyConfig.set("ch." + c.id, null); LobbyConfig.set("chDone." + c.id, null); }
		}
	}

	public static int progress(Challenge c) { rollDay(); return Math.min(c.goal, parse(LobbyConfig.get("ch." + c.id, "0"))); }
	public static boolean done(Challenge c) { rollDay(); return "1".equals(LobbyConfig.get("chDone." + c.id, "")); }

	// ---------------------------------------------------------------- stats (shown on your profile)

	public static int stat(String name) { return parse(LobbyConfig.get("stat." + name, "0")); }

	public static void addStat(String name, int amount) {
		LobbyConfig.set("stat." + name, Integer.toString(stat(name) + amount));
	}

	/** A minute played on a server (for "most played" on your profile). */
	public static void serverMinute(String server) {
		if (server == null || server.isBlank()) return;
		String key = "srvMin." + server.toLowerCase(java.util.Locale.ROOT);
		LobbyConfig.set(key, Integer.toString(parse(LobbyConfig.get(key, "0")) + 1));
	}

	/** The server you've played on the most, or "" if none yet. */
	public static String mostPlayedServer() {
		String best = "";
		int bestMin = 0;
		for (Map.Entry<String, String> e : LobbyConfig.withPrefix("srvMin.").entrySet()) {
			int m = parse(e.getValue());
			if (m > bestMin) { bestMin = m; best = e.getKey(); }
		}
		return best;
	}

	// ---------------------------------------------------------------- events

	/** Something happened (an emote, a message, a drop-in...): count it toward challenges and give XP. */
	public static synchronized void event(String type, int amount) {
		rollDay();
		switch (type) {
			case "emote" -> addStat("emotes", amount);
			case "drop" -> addStat("drops", amount);
			case "minute" -> addStat("minutes", amount);
			case "message", "dm" -> addStat("messages", amount);
			case "game" -> addStat("games", amount);
			case "squaddrop" -> addStat("squaddrops", amount);
			default -> {}
		}
		int gained = 0;
		int base = baseXp(type) * amount;
		int capLeft = DAILY_EVENT_CAP - parse(LobbyConfig.get("eventXpToday", "0"));
		if (base > 0 && capLeft > 0) {
			int g = Math.min(base, capLeft);
			gained += g;
			LobbyConfig.set("eventXpToday", Integer.toString(parse(LobbyConfig.get("eventXpToday", "0")) + g));
		}
		int dailiesDone = 0;
		for (Challenge c : daily()) if (advance(c, type, amount, false)) { gained += c.xp; dailiesDone++; }
		for (Challenge c : weekly()) if (advance(c, type, amount, true)) gained += c.xp;
		if (gained > 0) addXp(gained);
		if (dailiesDone > 0) event("dailydone", dailiesDone);
		checkGoals();
	}

	/** Moves a challenge along; true if this finished it. */
	private static boolean advance(Challenge c, String type, int amount, boolean weekly) {
		if (!c.event.equals(type) || done(c)) return false;
		int p = Math.min(c.goal, parse(LobbyConfig.get("ch." + c.id, "0")) + amount);
		LobbyConfig.set("ch." + c.id, Integer.toString(p));
		if (p < c.goal) return false;
		LobbyConfig.set("chDone." + c.id, "1");
		addCoins(c.coins);
		Notify.push(Notify.Kind.REWARD, (weekly ? "Weekly" : "Challenge") + " complete!", c.text + "  +" + c.xp + " XP  +" + c.coins + " coins", null, "", "pass");
		Sfx.challenge();
		return true;
	}

	/** A minute in a game: every 15 minutes you get a playtime reward (more if a squadmate is in the same game). */
	public static synchronized void playMinute(boolean withSquad) {
		int m = parse(LobbyConfig.get("playChunk", "0")) + 1;
		if (m < PLAY_CHUNK_MINUTES) { LobbyConfig.set("playChunk", Integer.toString(m)); return; }
		LobbyConfig.set("playChunk", "0");
		int xp = withSquad ? PLAY_CHUNK_XP * 3 / 2 : PLAY_CHUNK_XP;
		addCoins(PLAY_CHUNK_COINS);
		Notify.push(Notify.Kind.REWARD, PLAY_CHUNK_MINUTES + " minutes played!", "+" + xp + " XP" + (withSquad ? " (squad bonus)" : "") + "  +" + PLAY_CHUNK_COINS + " coins", null, "", "pass", "playtime", false);
		addXp(xp);
	}

	/** Minutes until your next playtime reward. */
	public static int minutesToPlayReward() {
		return PLAY_CHUNK_MINUTES - parse(LobbyConfig.get("playChunk", "0"));
	}

	/** You joined a game: counts for challenges, and the first one each day gives a bonus. */
	public static synchronized void gameJoined() {
		event("game", 1);
		if (!today().equals(LobbyConfig.get("firstGameDay", ""))) {
			LobbyConfig.set("firstGameDay", today());
			addCoins(50);
			Notify.push(Notify.Kind.REWARD, "First game of the day!", "+300 XP  +50 coins", null, "", "pass");
			addXp(300);
		}
	}

	/** Once a day when the lobby opens: a login reward that grows with your streak (up to 7 days). */
	public static synchronized void dailyLogin() {
		String last = LobbyConfig.get("loginDay", "");
		if (today().equals(last)) return;
		int streak = LocalDate.now().minusDays(1).toString().equals(last) ? parse(LobbyConfig.get("loginStreak", "0")) + 1 : 1;
		LobbyConfig.set("loginDay", today());
		LobbyConfig.set("loginStreak", Integer.toString(streak));
		int day = Math.min(streak, 7);
		int xp = 100 + 50 * day, coins = 20 * day;
		addCoins(coins);
		Notify.push(Notify.Kind.REWARD, "Daily login: day " + streak + (streak > 1 ? " streak!" : ""), "+" + xp + " XP  +" + coins + " coins" + (streak < 7 ? "  (come back tomorrow for more)" : ""), null, "", "pass");
		addXp(xp);
	}

	public static int loginStreak() { return parse(LobbyConfig.get("loginStreak", "0")); }

	// ---------------------------------------------------------------- weekly XP (friends leaderboard)

	public static String weekKey() { return thisWeek(); }

	/** XP you earned this week (resets every Monday). */
	public static int weekXp() {
		return thisWeek().equals(LobbyConfig.get("weekXpWeek", "")) ? parse(LobbyConfig.get("weekXp", "0")) : 0;
	}

	private static void addWeekXp(int amount) {
		if (amount <= 0) return;
		if (!thisWeek().equals(LobbyConfig.get("weekXpWeek", ""))) { LobbyConfig.set("weekXpWeek", thisWeek()); LobbyConfig.set("weekXp", "0"); }
		LobbyConfig.set("weekXp", Integer.toString(weekXp() + amount));
	}

	// ---------------------------------------------------------------- lifetime goals

	/** A goal with tiers: reach each tier for XP and coins. */
	public record Goal(String id, String text, String stat, int[] tiers, int xp, int coins) {
		/** How far you are right now. */
		public int value() {
			return switch (stat) {
				case "owned" -> ownedCount();
				case "hours" -> Progression.stat("minutes") / 60;
				default -> Progression.stat(stat);
			};
		}
		/** Tiers already reached (0..tiers.length). */
		public int reached() { return Math.min(tiers.length, parse(LobbyConfig.get("goal." + id, "0"))); }
		public int next() { return reached() < tiers.length ? tiers[reached()] : tiers[tiers.length - 1]; }
		public boolean complete() { return reached() >= tiers.length; }
		public int tierXp() { return xp * (reached() + 1); }
		public int tierCoins() { return coins * (reached() + 1); }
	}

	public static final Goal[] GOALS = {
		new Goal("hours", "Play for %d hours", "hours", new int[]{1, 5, 10, 25, 50, 100}, 800, 100),
		new Goal("games", "Join %d games", "games", new int[]{10, 50, 100, 250, 500}, 700, 100),
		new Goal("squaddrops", "Drop in with your squad %d times", "squaddrops", new int[]{5, 25, 50, 100}, 900, 120),
		new Goal("emotes", "Do %d emotes", "emotes", new int[]{50, 200, 500, 1000}, 500, 80),
		new Goal("messages", "Send %d messages", "messages", new int[]{50, 200, 500}, 500, 80),
		new Goal("owned", "Own %d shop items", "owned", new int[]{3, 10, 25}, 1000, 0),
		new Goal("gifts", "Send %d gifts", "giftsSent", new int[]{1, 5, 15}, 800, 100),
		new Goal("spins", "Spin the daily wheel %d times", "spins", new int[]{5, 20, 60}, 600, 100),
	};

	/** Gives the reward for any goal tiers you've reached. */
	public static synchronized void checkGoals() {
		for (Goal g : GOALS) {
			while (!g.complete() && g.value() >= g.next()) {
				int xpGain = g.tierXp(), coinGain = g.tierCoins();
				String text = String.format(g.text, g.next()).replaceAll("\\b1 (\\w+)s\\b", "1 $1");
				LobbyConfig.set("goal." + g.id, Integer.toString(g.reached() + 1));
				addCoins(coinGain);
				Notify.push(Notify.Kind.REWARD, "Goal reached!", text + "  +" + xpGain + " XP" + (coinGain > 0 ? "  +" + coinGain + " coins" : ""), null, "", "pass");
				Sfx.challenge();
				addXp(xpGain);
			}
		}
	}

	// ---------------------------------------------------------------- daily spin

	/** A prize on the daily wheel. kind: coins, xp, item (a random shop item), jackpot. */
	public record Prize(String label, String kind, int amount, int weight, int color) {}

	public static final Prize[] PRIZES = {
		new Prize("50 coins", "coins", 50, 20, 0xFFFFD54A),
		new Prize("150 XP", "xp", 150, 20, 0xFF5CF0B0),
		new Prize("100 coins", "coins", 100, 16, 0xFFFFB020),
		new Prize("300 XP", "xp", 300, 14, 0xFF3EE6FF),
		new Prize("250 coins", "coins", 250, 10, 0xFFFFA34A),
		new Prize("500 XP", "xp", 500, 10, 0xFFB06BFF),
		new Prize("MYSTERY ITEM", "item", 0, 6, 0xFFFF6AB0),
		new Prize("JACKPOT 1000", "coins", 1000, 4, 0xFFFF4D6D),
	};

	public static boolean spinReady() {
		return !today().equals(LobbyConfig.get("spinDay", "")) || Admin.isMe() && "1".equals(LobbyConfig.get("adminSpins", "0"));
	}

	/** Picks today's prize (index into PRIZES) and uses up today's spin. The reward is given by claim(). */
	public static synchronized int spin() {
		LobbyConfig.set("spinDay", today());
		int total = 0;
		for (Prize p : PRIZES) total += p.weight;
		int r = new Random().nextInt(total), pick = 0;
		for (int i = 0; i < PRIZES.length; i++) { r -= PRIZES[i].weight; if (r < 0) { pick = i; break; } }
		LobbyConfig.set("spinPending", Integer.toString(pick)); // kept until claimed, even if the game closes mid-spin
		return pick;
	}

	/** A prize you spun but didn't get yet (game closed mid-spin), or -1. */
	public static int pendingSpin() {
		String p = LobbyConfig.get("spinPending", null);
		return p == null ? -1 : Math.max(0, Math.min(PRIZES.length - 1, parse(p)));
	}

	/** Gives the prize. Returns what you got, as text. */
	public static synchronized String claim(int index) {
		LobbyConfig.set("spinPending", null);
		Prize p = PRIZES[index];
		addStat("spins", 1);
		String got;
		switch (p.kind) {
			case "xp" -> { addXp(p.amount); got = "+" + p.amount + " XP"; }
			case "item" -> {
				List<Shop.Item> pool = new ArrayList<>();
				for (Shop.Item i : Shop.all()) if (!i.owned() && i.price() <= 700) pool.add(i);
				if (pool.isEmpty()) { addCoins(500); got = "+500 coins (you own everything!)"; }
				else {
					Shop.Item i = pool.get(new Random().nextInt(pool.size()));
					grant(i.kind(), i.id());
					got = i.name() + " (" + i.kindName() + ")";
				}
			}
			default -> { addCoins(p.amount); got = "+" + p.amount + " coins"; }
		}
		Notify.push(Notify.Kind.REWARD, "Daily spin: " + p.label + "!", got, null, "", "spin");
		checkGoals();
		return got;
	}

	// ---------------------------------------------------------------- wishlist

	public static boolean wished(String key) {
		for (String s : LobbyConfig.get("wishlist", "").split(",")) if (s.equals(key)) return true;
		return false;
	}

	public static synchronized void toggleWish(String key) {
		Set<String> s = new LinkedHashSet<>();
		for (String x : LobbyConfig.get("wishlist", "").split(",")) if (!x.isBlank()) s.add(x);
		if (!s.remove(key)) s.add(key);
		LobbyConfig.set("wishlist", s.isEmpty() ? null : String.join(",", s));
	}

	/** Once a day: tell you if something on your wishlist is in today's shop. */
	public static void checkWishlist() {
		if (today().equals(LobbyConfig.get("wishDay", ""))) return;
		LobbyConfig.set("wishDay", today());
		List<Shop.Item> today = new ArrayList<>(Shop.featured());
		today.addAll(Shop.daily());
		for (Shop.Item i : today) {
			if (!i.owned() && wished(i.key()))
				Notify.push(Notify.Kind.SHOP, "On your wishlist: " + i.name(), Shop.onSale(i) ? "It's in today's deals: " + Shop.price(i) + " coins (25% off)!" : "It's featured in the shop today", null, "", "shop");
		}
	}

	// ---------------------------------------------------------------- recent games

	/** A game you played: where, how long, and who from your squad was there. */
	public record Played(String where, String name, int minutes, String with, String day) {}

	public static List<Played> recentGames() {
		List<Played> out = new ArrayList<>();
		for (String row : LobbyConfig.get("recentGames", "").split("\n")) {
			String[] f = row.split("\t", -1);
			if (f.length >= 5) out.add(new Played(f[0], f[1], parse(f[2]), f[3], f[4]));
		}
		return out;
	}

	public static synchronized void recordGame(String where, String name, int minutes, String with) {
		if (where == null || where.isBlank()) return;
		List<Played> games = recentGames();
		games.addFirst(new Played(where, name == null ? where : name, minutes, with == null ? "" : with, today()));
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < Math.min(12, games.size()); i++) {
			Played p = games.get(i);
			if (!sb.isEmpty()) sb.append('\n');
			sb.append(clean(p.where)).append('\t').append(clean(p.name)).append('\t').append(p.minutes).append('\t').append(clean(p.with)).append('\t').append(p.day);
		}
		LobbyConfig.set("recentGames", sb.toString());
	}

	private static String clean(String s) { return s.replace('\t', ' ').replace('\n', ' '); }

	public static synchronized void addXp(int amount) {
		addWeekXp(amount);
		int before = level();
		LobbyConfig.set("xp", Integer.toString(Math.max(0, xp() + amount)));
		int after = level();
		if (after > before) {
			List<String> names = new ArrayList<>();
			int coins = 0;
			for (int l = before + 1; l <= after; l++) {
				for (Reward r : rewardsAt(l)) names.add(r.name());
				coins += levelCoins(l);
			}
			addCoins(coins);
			Notify.push(Notify.Kind.LEVEL, "LEVEL UP! You're level " + after, (names.isEmpty() ? "" : "Unlocked: " + String.join(", ", names) + "  ") + "+" + coins + " coins", null, "", "pass");
			Sfx.levelUp();
			PartyClient.profileChanged();
		}
	}

	/** Coins for reaching a level: 100, and 500 on every 10th. */
	public static int levelCoins(int level) { return level % 10 == 0 ? 500 : 100; }

	// ---------------------------------------------------------------- coins and things you own

	public static int coins() {
		String c = LobbyConfig.get("coins", null);
		if (c == null) { // first time: coins for the levels you already have, plus a starter pack
			int start = 250;
			for (int l = 2; l <= level(); l++) start += levelCoins(l);
			LobbyConfig.set("coins", Integer.toString(start));
			return start;
		}
		return parse(c);
	}

	public static synchronized void addCoins(int n) {
		if (n == 0) return;
		LobbyConfig.set("coins", Integer.toString(Math.max(0, coins() + n)));
	}

	/** Takes coins if you have enough. */
	public static synchronized boolean spend(int n) {
		if (coins() < n) return false;
		LobbyConfig.set("coins", Integer.toString(coins() - n));
		addStat("spent", n);
		return true;
	}

	private static Set<String> ownedSet() {
		Set<String> out = new LinkedHashSet<>();
		for (String s : LobbyConfig.get("owned", "").split(",")) if (!s.isBlank()) out.add(s.trim());
		return out;
	}

	public static boolean owns(Kind kind, String id) { return ownedSet().contains(kind.name() + ":" + id); }

	public static synchronized void grant(Kind kind, String id) {
		Set<String> s = ownedSet();
		if (s.add(kind.name() + ":" + id)) LobbyConfig.set("owned", String.join(",", s));
	}

	public static int ownedCount() { return ownedSet().size(); }

	/** Do you have this? From the pass (your level), the item shop, or admin unlock-all. */
	public static boolean has(Kind kind, String id, int level) {
		return level <= level() || owns(kind, id) || Admin.unlockAll();
	}

	// ---------------------------------------------------------------- styles

	/** A colour you can wear: glow pad, name colour, profile banner, avatar frame or card effect. "rainbow" animates. */
	public record Style(String id, String name, int color, int level) {}

	public static final Style[] PADS = {
		new Style("theme", "Theme colour", 0, 1),
		new Style("mint", "Mint", 0xFF5CF0B0, 2),
		new Style("gold", "Gold", 0xFFFFD54A, 3),
		new Style("violet", "Violet", 0xFFB06BFF, 5),
		new Style("ice", "Ice", 0xFF8FE8FF, 7),
		new Style("fire", "Fire", 0xFFFF6A2B, 10),
		new Style("rose", "Rose", 0xFFFF6AB0, 12),
		new Style("rainbow", "Rainbow", 0, 15),
		new Style("void", "Void", 0xFF3B2A7A, 20),
		new Style("toxic", "Toxic", 0xFF9BFF2E, 27),
		new Style("blood", "Crimson", 0xFFD0102E, 33),
		new Style("plasma", "Plasma", 0xFFFF3BF0, 45),
		new Style("sun", "Sunburst", 0xFFFFB020, SHOP),
		new Style("arctic", "Arctic", 0xFFDFFBFF, SHOP),
	};

	public static final Style[] TAGS = {
		new Style("white", "White", 0xFFFFFFFF, 1),
		new Style("sky", "Sky", 0xFF7CD4FF, 2),
		new Style("lime", "Lime", 0xFFB6FF3B, 4),
		new Style("gold", "Gold", 0xFFFFD54A, 6),
		new Style("pink", "Pink", 0xFFFF8AD8, 8),
		new Style("orange", "Orange", 0xFFFFA34A, 11),
		new Style("rainbow", "Rainbow", 0, 15),
		new Style("mint", "Mint", 0xFF5CF0B0, 22),
		new Style("lava", "Lava", 0xFFFF5530, 29),
		new Style("royal", "Royal", 0xFFB78CFF, 38),
		new Style("electric", "Electric", 0xFF3EE6FF, SHOP),
		new Style("cherry", "Cherry", 0xFFFF4D6D, SHOP),
	};

	/** Profile card banners (the strip behind your name). Some have patterns (see ProfileArt). */
	public static final Style[] BANNERS = {
		new Style("night", "Night", 0xFF2A2366, 1),
		new Style("sunset", "Sunset", 0xFFE0703A, 3),
		new Style("ocean", "Ocean", 0xFF1E7FC2, 7),
		new Style("forest", "Forest", 0xFF2E8A4A, 13),
		new Style("candy", "Candy", 0xFFFF6AB0, 18),
		new Style("gold", "Gold Rush", 0xFFD9A520, 24),
		new Style("galaxy", "Galaxy", 0xFF6A2BD9, 31),
		new Style("lava", "Lava", 0xFFC2301A, 37),
		new Style("ice", "Glacier", 0xFF7FD8F0, 43),
		new Style("rainbow", "Rainbow", 0, 55),
		new Style("legend", "Legend", 0xFF111111, 70),
		new Style("stripes", "Racing Stripes", 0xFFE0203A, SHOP),
		new Style("starry", "Starry Night", 0xFF141A4A, SHOP),
		new Style("aurora", "Aurora", 0xFF20C090, SHOP),
		new Style("checker", "Checkered", 0xFF2A2A2A, SHOP),
	};

	/** The ring around your face on your profile card. */
	public static final Style[] FRAMES = {
		new Style("none", "None", 0, 1),
		new Style("bronze", "Bronze", 0xFFC87A3A, 4),
		new Style("silver", "Silver", 0xFFD0D8E4, 9),
		new Style("gold", "Gold", 0xFFFFC83A, 20),
		new Style("diamond", "Diamond", 0xFF7FE8FF, 35),
		new Style("rainbow", "Rainbow", 0, 60),
		new Style("champion", "Champion", 0xFFFF4D6D, 90),
		new Style("flame", "Flame", 0xFFFF6A1E, SHOP),
		new Style("neon", "Neon Pulse", 0xFFFF3BF0, SHOP),
		new Style("leaf", "Vines", 0xFF4EA03A, SHOP),
	};

	/** Animated particles on your profile card. */
	public static final Style[] EFFECTS = {
		new Style("none", "None", 0, 1),
		new Style("sparkle", "Sparkles", 0xFFFFE9A8, 11),
		new Style("snow", "Snowfall", 0xFFFFFFFF, 17),
		new Style("bubbles", "Bubbles", 0xFF8FE8FF, 23),
		new Style("stars", "Shooting Stars", 0xFFFFD54A, 36),
		new Style("embers", "Embers", 0xFFFF8A1E, SHOP),
		new Style("hearts", "Hearts", 0xFFFF6AB0, SHOP),
		new Style("confetti", "Confetti", 0xFF5CF0B0, SHOP),
	};

	public record Title(String id, String text, int level) {}

	public static final Title[] TITLES = {
		new Title("rookie", "Rookie", 1),
		new Title("squadup", "Squad Up", 3),
		new Title("starter", "Party Starter", 5),
		new Title("dancer", "Dance Machine", 8),
		new Title("dropper", "Drop Legend", 12),
		new Title("owl", "Night Owl", 16),
		new Title("trend", "Trendsetter", 21),
		new Title("champ", "Champion", 26),
		new Title("vip", "VIP", 32),
		new Title("mythic", "Mythic", 40),
		new Title("legend", "Squadfall Legend", 50),
		new Title("goat", "The GOAT", 65),
		new Title("immortal", "Immortal", 80),
		new Title("max", "MAX LEVEL", 100),
		new Title("spender", "Big Spender", SHOP),
		new Title("main", "Main Character", SHOP),
		new Title("built", "Built Different", SHOP),
		new Title("chill", "Just Vibing", SHOP),
		new Title("clutch", "Clutch King", SHOP),
	};

	public static Title titleById(String id) {
		for (Title t : TITLES) if (t.id.equals(id)) return t;
		return TITLES[0];
	}

	public static String titleId() { return LobbyConfig.get("profileTitle", "rookie"); }
	public static String bannerId() { return LobbyConfig.get("profileBanner", "night"); }
	public static String frameId() { return LobbyConfig.get("profileFrame", "none"); }
	public static String effectId() { return LobbyConfig.get("profileEffect", "none"); }
	public static String favEmote() { return LobbyConfig.get("profileEmote", ""); }

	public static void chooseTitle(Title t) {
		if (!has(Kind.TITLE, t.id, t.level)) return;
		LobbyConfig.set("profileTitle", t.id);
		event("profile", 1);
	}

	public static void chooseBanner(Style s) { chooseStyle(Kind.BANNER, "profileBanner", s); }
	public static void chooseFrame(Style s) { chooseStyle(Kind.FRAME, "profileFrame", s); }
	public static void chooseEffect(Style s) { chooseStyle(Kind.EFFECT, "profileEffect", s); }

	public static void chooseFavEmote(String id) {
		LobbyConfig.set("profileEmote", id == null || id.isEmpty() ? null : id);
		event("profile", 1);
	}

	private static void chooseStyle(Kind kind, String key, Style s) {
		if (!has(kind, s.id, s.level)) return;
		LobbyConfig.set(key, s.id);
		event("profile", 1);
	}

	public static Style byId(Style[] list, String id) {
		for (Style s : list) if (s.id.equals(id)) return s;
		return list[0];
	}

	public static String padId() { return LobbyConfig.get("padStyle", "theme"); }
	public static String tagId() { return LobbyConfig.get("tagStyle", "white"); }

	public static void choose(boolean pad, Style s) {
		if (!has(pad ? Kind.PAD : Kind.TAG, s.id, s.level)) return;
		LobbyConfig.set(pad ? "padStyle" : "tagStyle", s.id);
		event("profile", 1);
	}

	/** Fully saturated-ish colour around the wheel. */
	public static int hue(float h) {
		float r = Math.abs(h * 6 - 3) - 1, g = 2 - Math.abs(h * 6 - 2), b = 2 - Math.abs(h * 6 - 4);
		int ri = (int) (255 * (0.4f + 0.6f * Math.max(0, Math.min(1, r))));
		int gi = (int) (255 * (0.4f + 0.6f * Math.max(0, Math.min(1, g))));
		int bi = (int) (255 * (0.4f + 0.6f * Math.max(0, Math.min(1, b))));
		return 0xFF000000 | (ri << 16) | (gi << 8) | bi;
	}

	/** The colour to draw for a style id right now (rainbow cycles), or 0 for "use the theme". */
	public static int color(Style[] list, String id) {
		Style s = byId(list, id);
		if (s.id.equals("rainbow")) { // (not colour == -1: white 0xFFFFFFFF is -1 too)
			float h = (System.currentTimeMillis() % 4000) / 4000f;
			return hue(h);
		}
		return s.color;
	}

	// ---------------------------------------------------------------- badges (earned, shown on your profile)

	public record Badge(String id, String text, int color) {}

	/** Badges you've earned, best first. */
	public static List<Badge> badges() {
		List<Badge> out = new ArrayList<>();
		if (Admin.isMe() && Admin.showBadge()) out.add(new Badge("admin", "ADMIN", 0xFFFF4D6D));
		int lv = level();
		if (lv >= 100) out.add(new Badge("lv100", "LV 100", 0xFFFF6AB0));
		else if (lv >= 50) out.add(new Badge("lv50", "LV 50", 0xFFFFD54A));
		else if (lv >= 25) out.add(new Badge("lv25", "LV 25", 0xFF7FE8FF));
		else if (lv >= 10) out.add(new Badge("lv10", "LV 10", 0xFF5CF0B0));
		if (stat("minutes") >= 600) out.add(new Badge("veteran", "VETERAN", 0xFFB78CFF));
		if (stat("squaddrops") >= 10) out.add(new Badge("squad", "SQUAD GOALS", 0xFF8FE8FF));
		if (ownedCount() >= 5) out.add(new Badge("collector", "COLLECTOR", 0xFFFFA34A));
		if (stat("emotes") >= 100) out.add(new Badge("dancer", "DANCER", 0xFFFF8AD8));
		if (stat("messages") >= 100) out.add(new Badge("chatty", "CHATTY", 0xFFB6FF3B));
		if (loginStreak() >= 7) out.add(new Badge("streak", "7-DAY STREAK", 0xFFFFB020));
		return out;
	}

	public static Badge badgeById(String id) {
		return switch (id) {
			case "admin" -> new Badge("admin", "ADMIN", 0xFFFF4D6D);
			case "lv100" -> new Badge(id, "LV 100", 0xFFFF6AB0);
			case "lv50" -> new Badge(id, "LV 50", 0xFFFFD54A);
			case "lv25" -> new Badge(id, "LV 25", 0xFF7FE8FF);
			case "lv10" -> new Badge(id, "LV 10", 0xFF5CF0B0);
			case "veteran" -> new Badge(id, "VETERAN", 0xFFB78CFF);
			case "squad" -> new Badge(id, "SQUAD GOALS", 0xFF8FE8FF);
			case "collector" -> new Badge(id, "COLLECTOR", 0xFFFFA34A);
			case "dancer" -> new Badge(id, "DANCER", 0xFFFF8AD8);
			case "chatty" -> new Badge(id, "CHATTY", 0xFFB6FF3B);
			case "streak" -> new Badge(id, "7-DAY STREAK", 0xFFFFB020);
			default -> null;
		};
	}

	// ---------------------------------------------------------------- the free pass

	public enum Kind { EMOTE, OUTFIT, HAT, BACK, TITLE, BANNER, FRAME, EFFECT, PAD, TAG, THEME }

	public static String kindName(Kind kind) {
		return switch (kind) {
			case EMOTE -> "Emote";
			case OUTFIT -> "Outfit";
			case HAT -> "Hat";
			case BACK -> "Back item";
			case TITLE -> "Title";
			case BANNER -> "Banner";
			case FRAME -> "Avatar frame";
			case EFFECT -> "Card effect";
			case PAD -> "Glow pad";
			case TAG -> "Name colour";
			case THEME -> "Lobby theme";
		};
	}

	public record Reward(Kind kind, String id, String name, int level) {
		public String kindName() { return Progression.kindName(kind); }
	}

	private static List<Reward> all;

	/** Everything the pass gives, level by level (level 1 = what you start with). Item shop things aren't in it. */
	public static synchronized List<Reward> rewards() {
		if (all != null) return all;
		List<Reward> out = new ArrayList<>();
		for (var e : dev.squadlobby.client.ui.Emotes.Emote.values())
			out.add(new Reward(Kind.EMOTE, e.id, e.label, dev.squadlobby.client.ui.Emotes.unlockLevel(e)));
		for (var o : dev.squadlobby.client.skins.Outfits.ALL) out.add(new Reward(Kind.OUTFIT, o.id(), o.name(), o.level()));
		for (var h : dev.squadlobby.client.skins.Gear.HATS) out.add(new Reward(Kind.HAT, h.id(), h.name(), h.level()));
		for (var b : dev.squadlobby.client.skins.Gear.BACKS) out.add(new Reward(Kind.BACK, b.id(), b.name(), b.level()));
		for (Title t : TITLES) out.add(new Reward(Kind.TITLE, t.id, "\"" + t.text + "\"", t.level));
		for (Style s : BANNERS) out.add(new Reward(Kind.BANNER, s.id, s.name, s.level));
		for (Style s : FRAMES) if (!s.id.equals("none")) out.add(new Reward(Kind.FRAME, s.id, s.name, s.level));
		for (Style s : EFFECTS) if (!s.id.equals("none")) out.add(new Reward(Kind.EFFECT, s.id, s.name, s.level));
		for (Style s : PADS) out.add(new Reward(Kind.PAD, s.id, s.name, s.level));
		for (Style s : TAGS) out.add(new Reward(Kind.TAG, s.id, s.name, s.level));
		for (var t : dev.squadlobby.client.theme.HolidayTheme.values())
			if (t.unlockLevel > 1) out.add(new Reward(Kind.THEME, t.name(), t.displayName, t.unlockLevel));
		out.removeIf(r -> r.level > MAX_LEVEL);
		out.sort(Comparator.comparingInt(Reward::level));
		all = out;
		return all;
	}

	public static List<Reward> rewardsAt(int level) {
		List<Reward> out = new ArrayList<>();
		for (Reward r : rewards()) if (r.level == level) out.add(r);
		return out;
	}
}
