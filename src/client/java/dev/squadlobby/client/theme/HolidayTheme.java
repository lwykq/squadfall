package dev.squadlobby.client.theme;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.temporal.TemporalAdjusters;

/** Every look Squadfall can wear. AUTO picks one from today's date. */
public enum HolidayTheme {
	//            name              greeting                         bgTop       bgBottom    glowA     glowB     accent      action      actionDark  panel       particles
	SQUADFALL    ("Squadfall",      "Welcome back to Squadfall!",    0xFF1A1240, 0xFF07051A, 0x3EE6FF, 0x8A5CFF, 0xFF3EE6FF, 0xFFB6FF3B, 0xFF6FA81A, 0xC0140F33, Particles.STARS),
	NEW_YEAR     ("New Year",       "Happy New Year! Let's go!",     0xFF0B1030, 0xFF020208, 0xFFD54A, 0xFF4FD8, 0xFFFFD54A, 0xFFFFE27A, 0xFFB8901C, 0xC00E0E22, Particles.FIREWORKS),
	VALENTINES   ("Valentine's",    "Squad up with your favourites!", 0xFF4A0F2E, 0xFF14040D, 0xFF5C8A, 0xFFB3C6, 0xFFFF7AA2, 0xFFFF5C8A, 0xFFB02A55, 0xC0300A1E, Particles.HEARTS),
	ST_PATRICKS  ("St. Patrick's",  "Feeling lucky? Drop in!",        0xFF0C3A1E, 0xFF03140A, 0x3DDC6B, 0xFFD54A, 0xFF5CF08A, 0xFFFFD54A, 0xFFB8901C, 0xC00A2A16, Particles.CLOVERS),
	EASTER       ("Easter",         "Happy Easter! Egg-cellent drops!", 0xFF3B3470, 0xFF161233, 0xFFB3E6, 0xB3FFD9, 0xFFFFB3E6, 0xFFB3FFD9, 0xFF5FBF94, 0xC02A2452, Particles.EGGS),
	SUMMER       ("Summer",         "Summer break! Time to squad up!", 0xFF0F6FA8, 0xFF07253F, 0xFFE066, 0x66FFF0, 0xFFFFE066, 0xFFFF9E3D, 0xFFC26A12, 0xC00A3A5C, Particles.BUBBLES),
	HALLOWEEN    ("Halloween",      "Spooky season! Drop in if you dare.", 0xFF2A0F3D, 0xFF0A0310, 0xFF8A1E, 0x8A2BE2, 0xFFFF8A1E, 0xFFFF8A1E, 0xFFB3530A, 0xC01E0A2C, Particles.BATS),
	THANKSGIVING ("Thanksgiving",   "Thankful for my squad!",         0xFF4A2410, 0xFF160904, 0xFFA34A, 0xD9442B, 0xFFFFB066, 0xFFFFA34A, 0xFFB0581C, 0xC0361A0A, Particles.LEAVES),
	CHRISTMAS    ("Christmas",      "Merry Christmas! Let it snow!",  0xFF0E2A3A, 0xFF040D14, 0xE8F6FF, 0xFF3B4F, 0xFFFF4D5E, 0xFF5CE08A, 0xFF2E9A55, 0xC00A2030, Particles.SNOW),
	// year-round themes (unlocked with the Squadfall Pass)
	SPACE        ("Space Station",  "Orbit secured. Ready for drop!", 0xFF05061A, 0xFF000004, 0x6A8CFF, 0xFF6AD5, 0xFF7FA8FF, 0xFFB6FF3B, 0xFF6FA81A, 0xC00A0C26, Particles.STARS, 6),
	NEON         ("Neon City",      "The city never sleeps. Squad up!", 0xFF12052A, 0xFF05010D, 0xFF3BF0, 0x3EE6FF, 0xFFFF3BF0, 0xFF3EE6FF, 0xFF1A8FA8, 0xC0160830, Particles.RAIN, 11),
	OCEAN        ("Deep Ocean",     "Dive in with your squad!",        0xFF0A4A78, 0xFF02101E, 0x3EE6FF, 0x5CF0B0, 0xFF5CE6FF, 0xFFFFD54A, 0xFFB8901C, 0xC0062238, Particles.BUBBLES, 17),
	VOLCANO      ("Volcano",        "Things are heating up!",          0xFF3A0A06, 0xFF0C0302, 0xFF6A1E, 0xFFD54A, 0xFFFF7A2B, 0xFFFFD54A, 0xFFB8901C, 0xC02A0A06, Particles.EMBERS, 23),
	FOREST       ("Firefly Forest", "A quiet night... then the drop.", 0xFF0A1E1A, 0xFF020806, 0xB6FF3B, 0x5CF0B0, 0xFFB6FF3B, 0xFFFFE27A, 0xFFB8901C, 0xC0081A14, Particles.FIREFLIES, 28);

	public enum Particles { STARS, FIREWORKS, HEARTS, CLOVERS, EGGS, BUBBLES, BATS, LEAVES, SNOW, RAIN, EMBERS, FIREFLIES }

	public final String displayName, greeting;
	public final int bgTop, bgBottom, glowA, glowB, accent, action, actionDark, panel;
	public final Particles particles;
	/** Level needed to pick it (year-round themes come with the Squadfall Pass); holidays are free. */
	public final int unlockLevel;

	HolidayTheme(String displayName, String greeting, int bgTop, int bgBottom, int glowA, int glowB,
	             int accent, int action, int actionDark, int panel, Particles particles) {
		this(displayName, greeting, bgTop, bgBottom, glowA, glowB, accent, action, actionDark, panel, particles, 1);
	}

	HolidayTheme(String displayName, String greeting, int bgTop, int bgBottom, int glowA, int glowB,
	             int accent, int action, int actionDark, int panel, Particles particles, int unlockLevel) {
		this.unlockLevel = unlockLevel;
		this.displayName = displayName;
		this.greeting = greeting;
		this.bgTop = bgTop;
		this.bgBottom = bgBottom;
		this.glowA = glowA;
		this.glowB = glowB;
		this.accent = accent;
		this.action = action;
		this.actionDark = actionDark;
		this.panel = panel;
		this.particles = particles;
	}

	public boolean unlocked() {
		return dev.squadlobby.client.Progression.has(dev.squadlobby.client.Progression.Kind.THEME, name(), unlockLevel);
	}

	/** The holiday for a given day, or SQUADFALL when it's no holiday. */
	public static HolidayTheme forDate(LocalDate d) {
		MonthDay md = MonthDay.from(d);
		if (between(md, 12, 31, 12, 31) || between(md, 1, 1, 1, 3)) return NEW_YEAR;
		if (between(md, 2, 7, 2, 15)) return VALENTINES;
		if (between(md, 3, 10, 3, 18)) return ST_PATRICKS;
		LocalDate easter = easterSunday(d.getYear());
		if (!d.isBefore(easter.minusDays(7)) && !d.isAfter(easter.plusDays(1))) return EASTER;
		if (between(md, 6, 20, 8, 31)) return SUMMER;
		if (between(md, 10, 1, 11, 1)) return HALLOWEEN;
		LocalDate thanks = LocalDate.of(d.getYear(), 11, 1).with(TemporalAdjusters.dayOfWeekInMonth(4, DayOfWeek.THURSDAY));
		if (!d.isBefore(thanks.minusDays(6)) && !d.isAfter(thanks.plusDays(1))) return THANKSGIVING;
		if (between(md, 12, 1, 12, 30)) return CHRISTMAS;
		return SQUADFALL;
	}

	private static boolean between(MonthDay md, int m1, int d1, int m2, int d2) {
		return !md.isBefore(MonthDay.of(m1, d1)) && !md.isAfter(MonthDay.of(m2, d2));
	}

	/** Gregorian Easter (anonymous algorithm). */
	static LocalDate easterSunday(int y) {
		int a = y % 19, b = y / 100, c = y % 100, d = b / 4, e = b % 4, f = (b + 8) / 25, g = (b - f + 1) / 3;
		int h = (19 * a + b - d - g + 15) % 30, i = c / 4, k = c % 4, l = (32 + 2 * e + 2 * i - h - k) % 7;
		int m = (a + 11 * h + 22 * l) / 451;
		int month = (h + l - 7 * m + 114) / 31, day = ((h + l - 7 * m + 114) % 31) + 1;
		return LocalDate.of(y, month, day);
	}
}
