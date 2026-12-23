package dev.squadlobby.client.theme;

import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Menu songs, played on Minecraft's note-block instruments.
 * Each track is a list of steps separated by spaces; a step is a note ("C5", "F#4", "Bb3"),
 * a chord ("C4+E4+G4") or "." for silence. All tracks of a song advance together.
 * Jingle Bells and Auld Lang Syne are public-domain melodies; the rest are original tunes.
 */
public final class Songs {
	private Songs() {}

	public enum Instrument {
		HARP(SoundEvents.NOTE_BLOCK_HARP, 66), BASS(SoundEvents.NOTE_BLOCK_BASS, 42), BELL(SoundEvents.NOTE_BLOCK_BELL, 90),
		CHIME(SoundEvents.NOTE_BLOCK_CHIME, 90), FLUTE(SoundEvents.NOTE_BLOCK_FLUTE, 78), XYLOPHONE(SoundEvents.NOTE_BLOCK_XYLOPHONE, 90),
		IRON_XYLOPHONE(SoundEvents.NOTE_BLOCK_IRON_XYLOPHONE, 66), BANJO(SoundEvents.NOTE_BLOCK_BANJO, 66), BIT(SoundEvents.NOTE_BLOCK_BIT, 66),
		PLING(SoundEvents.NOTE_BLOCK_PLING, 66), GUITAR(SoundEvents.NOTE_BLOCK_GUITAR, 54), DIDGERIDOO(SoundEvents.NOTE_BLOCK_DIDGERIDOO, 42),
		COW_BELL(SoundEvents.NOTE_BLOCK_COW_BELL, 78), HAT(SoundEvents.NOTE_BLOCK_HAT, 66), SNARE(SoundEvents.NOTE_BLOCK_SNARE, 66);

		public final Holder<SoundEvent> sound;
		final int centerMidi; // the note this instrument plays at pitch 1.0

		Instrument(Holder<SoundEvent> sound, int centerMidi) {
			this.sound = sound;
			this.centerMidi = centerMidi;
		}

		/** Note-block pitch for a MIDI note, folded by octaves into the playable 0.5-2.0 range. */
		public float pitch(int midi) {
			while (midi < centerMidi - 12) midi += 12;
			while (midi > centerMidi + 12) midi -= 12;
			return (float) Math.pow(2, (midi - centerMidi) / 12.0);
		}
	}

	public record Track(Instrument instrument, float volume, List<int[]> steps) {}
	public record Song(String title, int ticksPerStep, List<Track> tracks, int length) {}

	private static Track track(Instrument inst, float vol, String notes) {
		List<int[]> steps = new ArrayList<>();
		for (String tok : notes.replace("|", " ").trim().split("\\s+")) {
			if (tok.isEmpty()) continue;
			if (tok.equals(".")) { steps.add(new int[0]); continue; }
			String[] parts = tok.split("\\+");
			int[] chord = new int[parts.length];
			for (int i = 0; i < parts.length; i++) chord[i] = midi(parts[i]);
			steps.add(chord);
		}
		return new Track(inst, vol, steps);
	}

	static int midi(String n) {
		String s = n.toUpperCase(Locale.ROOT);
		int base = switch (s.charAt(0)) {
			case 'C' -> 0; case 'D' -> 2; case 'E' -> 4; case 'F' -> 5; case 'G' -> 7; case 'A' -> 9; case 'B' -> 11;
			default -> throw new IllegalArgumentException("bad note " + n);
		};
		int i = 1;
		if (s.length() > 2 && s.charAt(1) == '#') { base++; i = 2; }
		else if (s.length() > 2 && s.charAt(1) == 'B') { base--; i = 2; }
		int octave = Integer.parseInt(s.substring(i));
		return 12 * (octave + 1) + base;
	}

	private static Song song(String title, int ticksPerStep, Track... tracks) {
		int len = 0;
		for (Track t : tracks) len = Math.max(len, t.steps().size());
		return new Song(title, ticksPerStep, List.of(tracks), len);
	}

	/** Repeats a pattern n times (handy for bass lines). */
	private static String rep(String s, int n) {
		return (" " + s).repeat(n).trim();
	}

	public static Song forTheme(HolidayTheme theme) {
		return switch (theme) {
			case CHRISTMAS -> song("Jingle Bells", 3,
				track(Instrument.BELL, 0.9f,
					"E5 . E5 . E5 . . . | E5 . E5 . E5 . . . | E5 . G5 . C5 . . D5 | E5 . . . . . . . |" +
					"F5 . F5 . F5 . . F5 | F5 . E5 . E5 . E5 E5 | E5 . D5 . D5 . E5 . | D5 . . . G5 . . . |" +
					"E5 . E5 . E5 . . . | E5 . E5 . E5 . . . | E5 . G5 . C5 . . D5 | E5 . . . . . . . |" +
					"F5 . F5 . F5 . . F5 | F5 . E5 . E5 . E5 E5 | G5 . G5 . F5 . D5 . | C5 . . . . . . . "),
				track(Instrument.CHIME, 0.35f,
					rep("C5+E5 . . . . . . .", 4) + " F5+A5 . . . . . . . C5+E5 . . . . . . . D5+F5 . . . . . . . B4+D5 . . . . . . . " +
					rep("C5+E5 . . . . . . .", 4) + " F5+A5 . . . . . . . C5+E5 . . . . . . . B4+D5 . . . . . . . C5+E5 . . . . . . ."),
				track(Instrument.BASS, 0.7f,
					rep("C3 . . . G2 . . .", 4) + " F2 . . . C3 . . . C3 . . . G2 . . . D3 . . . A2 . . . G2 . . . D3 . . . " +
					rep("C3 . . . G2 . . .", 4) + " F2 . . . C3 . . . C3 . . . G2 . . . G2 . . . D3 . . . C3 . . . G2 . . ."));

			// Public domain: Bach's Toccata in D minor (the spooky organ opening), then Grieg's
			// "In the Hall of the Mountain King", played twice, the second time an octave up.
			case HALLOWEEN -> song("Haunted Hall (Bach + Grieg)", 3,
				// organ intro
				track(Instrument.FLUTE, 0.85f,
					"A5 G5 A5 . . . . . G5 F5 E5 D5 C#5 . D5 . . . . . . . . . |" +
					"A4 G4 A4 . . . . . E4 F4 C#4 . D4 . . . . . . . . . . . |" +
					"A3 G3 A3 . . . . . G3 F3 E3 D3 C#3 . D3 . . . . . . . . . |" +
					"C#4+E4+G4+Bb4 . . . . . . . D4+F4+A4 . . . . . . . " + rep(".", 72)),
				track(Instrument.DIDGERIDOO, 0.55f,
					"A3 . A3 . . . . . G3 . E3 . C#3 . D3 . . . . . . . . . |" +
					"A2 . A2 . . . . . E2 . C#2 . D2 . . . . . . . . . . . |" +
					"A2 . A2 . . . . . G2 . E2 . C#2 . D2 . . . . . . . . . |" +
					"A2 . . . . . . . D2 . . . . . . . " + rep(".", 72)),
				// the Mountain King creeps in...
				track(Instrument.BELL, 0.75f, rep(".", 88) + " " +
					"B3 C#4 D4 E4 F#4 D4 F#4 . F4 C#4 F4 . E4 C4 E4 . B3 C#4 D4 E4 F#4 D4 F#4 B4 A4 F#4 D4 F#4 A4 . . . |" +
					"B4 C#5 D5 E5 F#5 D5 F#5 . F5 C#5 F5 . E5 C5 E5 . B4 C#5 D5 E5 F#5 D5 F#5 B5 A5 F#5 D5 F#5 A5 . . . |" +
					"B4+D5+F#5 . . . . . . ."),
				track(Instrument.BASS, 0.75f, rep(".", 88) + " " + rep("B2 . F#2 .", 16) + " B2 . . . . . . ."),
				track(Instrument.HAT, 0.25f, rep(".", 88) + " " + rep("A4 . . A4", 16) + " " + rep(".", 8)),
				track(Instrument.SNARE, 0.2f, rep(".", 120) + " " + rep(". . . . A4 . . .", 4) + " A4 . . . . . . ."));

			case NEW_YEAR -> song("Auld Lang Syne", 3,
				track(Instrument.FLUTE, 0.85f,
					". . . . . . G4 . | C5 . . C5 C5 . E5 . | D5 . . C5 D5 . E5 D5 | C5 . . C5 E5 . G5 . | A5 . . . . . A5 . |" +
					"G5 . . E5 E5 . C5 . | D5 . . C5 D5 . E5 D5 | C5 . . A4 A4 . G4 . | C5 . . . . . . . "),
				track(Instrument.HARP, 0.45f,
					". . . . . . . . | C4+E4+G4 . . . C4+E4+G4 . . . | G3+B3+D4 . . . G3+B3+D4 . . . | C4+E4+G4 . . . C4+E4+G4 . . . | F3+A3+C4 . . . F3+A3+C4 . . . |" +
					"C4+E4+G4 . . . C4+E4+G4 . . . | G3+B3+D4 . . . G3+B3+D4 . . . | F3+A3+C4 . . . G3+B3+D4 . . . | C4+E4+G4 . . . . . . . "),
				track(Instrument.BASS, 0.6f,
					". . . . . . . . | C3 . . . G2 . . . | G2 . . . D3 . . . | C3 . . . E3 . . . | F2 . . . C3 . . . |" +
					"C3 . . . G2 . . . | G2 . . . D3 . . . | F2 . . . G2 . . . | C3 . . . . . . . "));

			case VALENTINES -> song("Heart Drop", 4,
				track(Instrument.CHIME, 0.6f,
					"A5 . . G5 F5 . . . | C5 . . D5 F5 . . . | G5 . A5 . Bb5 . A5 . | G5 . . . . . . . |" +
					"A5 . . G5 F5 . . . | D5 . . E5 F5 . . . | E5 . F5 . G5 . E5 . | F5 . . . . . . . "),
				track(Instrument.HARP, 0.5f,
					"F3 A3 C4 F4 A4 F4 C4 A3 | D3 F3 A3 D4 F4 D4 A3 F3 | Bb2 D3 F3 Bb3 D4 Bb3 F3 D3 | C3 E3 G3 C4 E4 C4 G3 E3 |" +
					"F3 A3 C4 F4 A4 F4 C4 A3 | D3 F3 A3 D4 F4 D4 A3 F3 | C3 E3 G3 C4 E4 C4 G3 E3 | F3 A3 C4 F4 C4 A3 F3 ."));

			case ST_PATRICKS -> song("Lucky Jig", 2,
				track(Instrument.FLUTE, 0.8f,
					"G4 B4 D5 G5 D5 B4 | A4 C5 E5 F#5 E5 C5 | G4 B4 D5 G5 B5 G5 | D5 C5 A4 G4 . . |" +
					"B4 D5 G5 D5 B4 G4 | C5 E5 A5 E5 C5 A4 | B4 G4 D5 C5 A4 F#4 | G4 . . G4 . . "),
				track(Instrument.BANJO, 0.5f,
					"G3 . D4 G3 . D4 | D3 . A3 D3 . A3 | G3 . D4 G3 . D4 | D3 . A3 G3 . . |" +
					"G3 . D4 G3 . D4 | A3 . E4 A3 . E4 | G3 . D4 D3 . A3 | G3 . D4 G3 . . "),
				track(Instrument.HAT, 0.2f, rep("A4 . . A4 . .", 8)));

			case EASTER -> song("Egg Hunt", 3,
				track(Instrument.XYLOPHONE, 0.7f,
					"C5 E5 G5 E5 F5 A5 C6 A5 | G5 . E5 . C5 . . . | D5 F5 A5 F5 E5 G5 B5 G5 | C6 . . . G5 . . . |" +
					"A5 G5 F5 E5 D5 E5 F5 . | G5 F5 E5 D5 C5 . . . | D5 . G5 . E5 . C5 . | C5 . . . . . . . "),
				track(Instrument.PLING, 0.35f,
					"C4+E4 . . . F4+A4 . . . | C4+E4 . . . C4+G4 . . . | D4+F4 . . . C4+E4 . . . | E4+G4 . . . D4+G4 . . . |" +
					"F4+A4 . . . D4+F4 . . . | C4+E4 . . . G3+C4 . . . | B3+D4 . . . G3+B3 . . . | C4+E4 . . . . . . . "),
				track(Instrument.BASS, 0.55f, rep("C3 . . . G2 . . .", 2) + " D3 . . . C3 . . . C3 . . . G2 . . . F2 . . . C3 . . . G2 . . . C3 . . ."));

			case SUMMER -> song("Beach Drop", 3,
				track(Instrument.PLING, 0.6f,
					"C5 . E5 G5 . E5 . C5 | D5 . F5 A5 . F5 . D5 | E5 . G5 C6 . G5 . E5 | D5 . . B4 . . G4 . |" +
					"C5 . E5 G5 . A5 . G5 | F5 . E5 D5 . C5 . A4 | G4 . C5 . E5 . D5 . | C5 . . . . . . . "),
				track(Instrument.GUITAR, 0.5f,
					rep(". C4+E4 . C4+E4 . C4+E4 . C4+E4", 1) + " . D4+F4 . D4+F4 . D4+F4 . D4+F4 . C4+E4 . C4+E4 . C4+G4 . C4+G4 . B3+D4 . B3+D4 . B3+G4 . B3+G4" +
					" . C4+E4 . C4+E4 . C4+A4 . C4+A4 . A3+F4 . A3+F4 . A3+C4 . A3+C4 . G3+B3 . G3+B3 . G3+D4 . G3+D4 . C4+E4 . C4+E4 . . . ."),
				track(Instrument.BASS, 0.65f,
					"C3 . . C3 . . G2 . | D3 . . D3 . . A2 . | C3 . . C3 . . G2 . | G2 . . G2 . . D3 . |" +
					"C3 . . C3 . . A2 . | F2 . . F2 . . C3 . | G2 . . G2 . . D3 . | C3 . . . G2 . . ."),
				track(Instrument.HAT, 0.2f, rep(". . A4 . . . A4 A4", 8)));

			case THANKSGIVING -> song("Harvest Road", 4,
				track(Instrument.BANJO, 0.75f,
					"D4 F#4 A4 F#4 G4 B4 D5 B4 | A4 . F#4 . E4 . D4 . | G4 B4 D5 B4 A4 C#5 E5 C#5 | D5 . . . A4 . . . |" +
					"B4 A4 G4 F#4 E4 F#4 G4 . | A4 G4 F#4 E4 D4 . . . | E4 . A4 . F#4 . E4 . | D4 . . . . . . . "),
				track(Instrument.GUITAR, 0.5f,
					"D3 . A3 . G3 . D4 . | D3 . A3 . A2 . E3 . | G3 . D4 . A3 . E4 . | D3 . A3 . A2 . . . |" +
					"G3 . D4 . E3 . B3 . | A2 . E3 . D3 . A3 . | A2 . E3 . A2 . E3 . | D3 . A3 . D3 . . . "));

			case SQUADFALL -> song("Squadfall Theme", 3,
				track(Instrument.BIT, 0.45f,
					"A4 C5 E5 A5 E5 C5 A4 C5 | F4 A4 C5 F5 C5 A4 F4 A4 | C5 E5 G5 C6 G5 E5 C5 E5 | G4 B4 D5 G5 D5 B4 G4 B4 |" +
					"A4 C5 E5 A5 E5 C5 A4 C5 | F4 A4 C5 F5 C5 A4 F4 A4 | D5 F5 A5 D6 A5 F5 D5 F5 | E5 G#5 B5 E6 B5 G#5 E5 ."),
				track(Instrument.PLING, 0.5f,
					"A5 . . . . . E5 . | F5 . . . . . C5 . | G5 . . . E5 . . . | D5 . . . B4 . . . |" +
					"A5 . . . . . C6 . | A5 . . . . . F5 . | F5 . . . A5 . . . | G#5 . . . . . . . "),
				track(Instrument.BASS, 0.7f,
					"A2 . . A2 . . A2 . | F2 . . F2 . . F2 . | C3 . . C3 . . C3 . | G2 . . G2 . . G2 . |" +
					"A2 . . A2 . . A2 . | F2 . . F2 . . F2 . | D3 . . D3 . . D3 . | E2 . . E2 . . E2 ."),
				track(Instrument.SNARE, 0.2f, rep(". . . . A4 . . .", 8)));

			// ---- year-round themes: original tunes ----
			case SPACE -> song("Orbit", 4,
				track(Instrument.CHIME, 0.55f,
					"E5 . B5 . A5 . E5 . | D5 . A5 . G5 . D5 . | C5 . G5 . F#5 . C5 . | B4 . F#5 . E5 . . . |" +
					"E5 . B5 . A5 . E6 . | D6 . A5 . G5 . D5 . | C5 . E5 . G5 . B5 . | E5 . . . . . . . "),
				track(Instrument.BIT, 0.3f, rep("E3 B3 E4 B3", 4) + " " + rep("C3 G3 C4 G3", 2) + " " + rep("B2 F#3 B3 F#3", 2) +
					" " + rep("E3 B3 E4 B3", 4) + " " + rep("C3 G3 C4 G3", 2) + " " + rep("E3 B3 E4 B3", 2)),
				track(Instrument.BASS, 0.55f, rep("E2 . . . . . . .", 2) + " C2 . . . . . . . B1 . . . . . . . " + rep("E2 . . . . . . .", 2) + " C2 . . . . . . . E2 . . . . . . ."));

			case NEON -> song("Night Drive", 2,
				track(Instrument.BIT, 0.5f,
					"A4 . C5 . E5 . A5 . G5 . E5 . C5 . D5 . | F4 . A4 . C5 . F5 . E5 . C5 . A4 . C5 . |" +
					"G4 . B4 . D5 . G5 . F#5 . D5 . B4 . D5 . | E4 . G#4 . B4 . E5 . D5 . B4 . G#4 . B4 . "),
				track(Instrument.BASS, 0.7f, rep("A2 A2 . A2 . A2 A3 .", 2) + " " + rep("F2 F2 . F2 . F2 F3 .", 2) + " " +
					rep("G2 G2 . G2 . G2 G3 .", 2) + " " + rep("E2 E2 . E2 . E2 E3 .", 2)),
				track(Instrument.HAT, 0.22f, rep(". . A4 . . . A4 .", 8)),
				track(Instrument.SNARE, 0.25f, rep(". . . . A4 . . .", 8)));

			case OCEAN -> song("Tide Pool", 4,
				track(Instrument.HARP, 0.55f,
					"D4 F#4 A4 D5 A4 F#4 | G3 B3 D4 G4 D4 B3 | A3 C#4 E4 A4 E4 C#4 | D4 F#4 A4 D5 . . |" +
					"B3 D4 F#4 B4 F#4 D4 | G3 B3 D4 G4 D4 B3 | A3 C#4 E4 A4 G4 E4 | D4 . . . . . "),
				track(Instrument.FLUTE, 0.45f,
					"F#5 . . E5 . D5 | D5 . . B4 . . | C#5 . . E5 . A5 | F#5 . . . . . |" +
					"F#5 . . A5 . B5 | G5 . . F#5 . E5 | E5 . . C#5 . E5 | D5 . . . . . "));

			case VOLCANO -> song("Magma Run", 2,
				track(Instrument.DIDGERIDOO, 0.6f, rep("D2 . D2 . F2 . D2 . G2 . D2 . F2 . E2 .", 2) + " " + rep("Bb1 . Bb1 . D2 . Bb1 . C2 . C2 . D2 . . .", 2)),
				track(Instrument.GUITAR, 0.5f,
					"D4 . . F4 . . G4 . A4 . . G4 . F4 . . | D4 . . F4 . . G4 . Bb4 . A4 . G4 . . . |" +
					"Bb3 . . D4 . . F4 . E4 . . D4 . C4 . . | D4 . . . A3 . . . D4 . . . . . . . "),
				track(Instrument.SNARE, 0.3f, rep("A4 . . . A4 . A4 .", 8)),
				track(Instrument.BASS, 0.5f, rep("D2 . . . . . . .", 4) + " " + rep("Bb1 . . . C2 . . .", 2) + " D2 . . . . . . . D2 . . . . . . ."));

			case FOREST -> song("Campfire Song", 4,
				track(Instrument.BANJO, 0.55f,
					"G3 B3 D4 B3 | C4 E4 G4 E4 | D4 F#4 A4 F#4 | G3 B3 D4 . |" +
					"E4 G4 B4 G4 | C4 E4 G4 E4 | D4 F#4 A4 D4 | G3 . . . "),
				track(Instrument.FLUTE, 0.4f,
					"D5 . . B4 | E5 . G5 . | F#5 . E5 D5 | B4 . . . |" +
					"B4 . D5 E5 | G5 . E5 . | D5 . C5 A4 | G4 . . . "),
				track(Instrument.BASS, 0.5f, "G2 . . . | C3 . . . | D3 . . . | G2 . . . | E2 . . . | C3 . . . | D3 . . . | G2 . . . "));
		};
	}
}
