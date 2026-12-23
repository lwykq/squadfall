package dev.squadlobby.client.ui;

import net.minecraft.client.model.geom.ModelPart;

/**
 * Lobby emotes. Each one poses the player model from the time since it started, so every
 * squadmate's screen shows the same moment of the dance (start times are synced by PartyClient).
 * All choreography here is Squadfall's own.
 */
public final class Emotes {
	private Emotes() {}

	public enum Emote {
		WAVE("wave", "Wave", 3000),
		GROOVE("groove", "Groove", 0),
		SIDE_SHUFFLE("shuffle", "Side Shuffle", 0),
		SPIN("spin", "Spin", 2000),
		CHEER("cheer", "Cheer", 4000),
		DAB("dab", "Dab", 2200),
		ROBOT("robot", "Robot", 0),
		HYPE("hype", "Hype Jump", 0),
		CLAP("clap", "Clap", 3000),
		BOW("bow", "Bow", 2500),
		SALUTE("salute", "Salute", 2500),
		CHILL("chill", "Chill", 0),
		AIR_GUITAR("guitar", "Air Guitar", 0),
		HEAD_BANG("headbang", "Head Bang", 0),
		FLEX("flex", "Flex", 3000),
		DISCO("disco", "Disco Point", 0),
		SHRUG("shrug", "Shrug", 2000),
		FACEPALM("facepalm", "Facepalm", 2500),
		JUMPING_JACKS("jacks", "Jumping Jacks", 0),
		FIST_PUMP("fistpump", "Fist Pump", 3000),
		ZOMBIE("zombie", "Zombie Walk", 0),
		LAUGH("laugh", "Laugh", 3000),
		SPRINKLER("sprinkler", "Sprinkler", 0),
		WIGGLE("wiggle", "Wiggle", 0),
		THUMBS_UP("thumbs", "Thumbs Up", 2000),
		POINT("point", "Point", 2000),
		HEART_HANDS("heart", "Heart Hands", 3000),
		MEDITATE("meditate", "Meditate", 0),
		SWIM("swim", "Land Swim", 0),
		BOXING("boxing", "Shadow Box", 0),
		KARATE("karate", "Karate Kick", 2400),
		CHICKEN("chicken", "Chicken Flap", 0),
		TANTRUM("tantrum", "Tantrum", 3000),
		WINDMILL("windmill", "Windmill", 0),
		CONDUCTOR("conductor", "Conductor", 0),
		SLEEPY("sleepy", "Sleepy", 0),
		TREE_POSE("tree", "Tree Pose", 0),
		RUN_IN_PLACE("run", "Run In Place", 0),
		BIG_WAVE("bigwave", "Big Wave", 3000),
		SKIP_ROPE("skip", "Skip Rope", 0),
		// item shop emotes (bought with coins)
		HELICOPTER("helicopter", "Helicopter", 0),
		POGO("pogo", "Pogo", 0),
		TWIST("twist", "The Twist", 0),
		PENGUIN("penguin", "Penguin Waddle", 0),
		CELEBRATE("celebrate", "Celebration", 4000),
		SLIDE("slide", "Slide Back", 0);

		public final String id, label;
		/** How long it plays; 0 loops until you pick another emote or stop. */
		public final long durationMs;

		Emote(String id, String label, long durationMs) {
			this.id = id;
			this.label = label;
			this.durationMs = durationMs;
		}

		public static Emote byId(String id) {
			if (id == null || id.isEmpty()) return null;
			for (Emote e : values()) if (e.id.equals(id)) return e;
			return null;
		}
	}

	/** Squadfall Pass: the first 10 emotes are yours from the start, then one more unlocks each level. */
	public static int unlockLevel(Emote e) {
		if (e.ordinal() >= Emote.HELICOPTER.ordinal()) return dev.squadlobby.client.Progression.SHOP; // item shop only
		return e.ordinal() < 10 ? 1 : e.ordinal() - 8;
	}

	public static boolean unlocked(Emote e) {
		return e != null && dev.squadlobby.client.Progression.has(dev.squadlobby.client.Progression.Kind.EMOTE, e.id, unlockLevel(e));
	}

	/** Short lock label: "LV 12", or "SHOP" for item shop emotes. */
	public static String lockText(Emote e) {
		return unlockLevel(e) >= dev.squadlobby.client.Progression.SHOP ? "SHOP" : "LV " + unlockLevel(e);
	}

	/** "unlocks at level 12" / "is in the item shop". */
	public static String lockReason(Emote e) {
		return unlockLevel(e) >= dev.squadlobby.client.Progression.SHOP ? "is in the item shop" : "unlocks at level " + unlockLevel(e);
	}

	/** Your 8 favourites: the first page of the emote wheel. Picked in Locker > Emotes. */
	public static java.util.List<Emote> wheel() {
		java.util.List<Emote> out = new java.util.ArrayList<>();
		String saved = dev.squadlobby.client.LobbyConfig.get("emoteWheel", "");
		for (String id : saved.split(",")) {
			Emote e = Emote.byId(id.trim());
			if (e != null && unlocked(e) && !out.contains(e) && out.size() < 8) out.add(e);
		}
		for (Emote e : Emote.values()) { // fill any empty slots with the defaults
			if (out.size() >= 8) break;
			if (!out.contains(e) && unlocked(e)) out.add(e);
		}
		return out;
	}

	public static void setWheelSlot(int slot, Emote e) {
		if (!unlocked(e)) return;
		java.util.List<Emote> w = wheel();
		if (slot >= w.size()) return;
		int existing = w.indexOf(e);
		if (existing >= 0 && existing != slot) w.set(existing, w.get(slot)); // swap so nothing is listed twice
		w.set(slot, e);
		StringBuilder sb = new StringBuilder();
		for (Emote x : w) { if (!sb.isEmpty()) sb.append(','); sb.append(x.id); }
		dev.squadlobby.client.LobbyConfig.set("emoteWheel", sb.toString());
	}

	/** The parts we animate, looked up once per model. */
	public static final class Rig {
		final ModelPart head, body, rightArm, leftArm, rightLeg, leftLeg;
		// smooth blending between poses (start/stop/switch of an emote)
		private final float[] last = new float[36], from = new float[36], cur = new float[36];
		private boolean hasLast;
		private String key = "";
		private long blendStart;
		private float lastSpin, fromSpin;

		private ModelPart[] parts() { return new ModelPart[]{head, body, rightArm, leftArm, rightLeg, leftLeg}; }

		private void read(float[] out) {
			ModelPart[] ps = parts();
			for (int i = 0; i < 6; i++) {
				ModelPart p = ps[i];
				if (p == null) continue;
				out[i * 6] = p.xRot; out[i * 6 + 1] = p.yRot; out[i * 6 + 2] = p.zRot;
				out[i * 6 + 3] = p.x; out[i * 6 + 4] = p.y; out[i * 6 + 5] = p.z;
			}
		}

		private void write(float[] in) {
			ModelPart[] ps = parts();
			for (int i = 0; i < 6; i++) {
				ModelPart p = ps[i];
				if (p == null) continue;
				p.xRot = in[i * 6]; p.yRot = in[i * 6 + 1]; p.zRot = in[i * 6 + 2];
				p.x = in[i * 6 + 3]; p.y = in[i * 6 + 4]; p.z = in[i * 6 + 5];
			}
		}

		public Rig(ModelPart root) {
			head = child(root, "head");
			body = child(root, "body");
			rightArm = child(root, "right_arm");
			leftArm = child(root, "left_arm");
			rightLeg = child(root, "right_leg");
			leftLeg = child(root, "left_leg");
		}

		private static ModelPart child(ModelPart root, String name) {
			try { return root.getChild(name); } catch (RuntimeException e) { return null; }
		}

		void lift(float dy) { // negative = up (model Y points down)
			for (ModelPart p : new ModelPart[]{head, body, rightArm, leftArm, rightLeg, leftLeg}) if (p != null) p.y += dy;
		}

		void shift(float dx) {
			for (ModelPart p : new ModelPart[]{head, body, rightArm, leftArm, rightLeg, leftLeg}) if (p != null) p.x += dx;
		}
	}

	private static final float BLEND_SECONDS = 0.3f;

	/**
	 * Poses the model like pose(), but eases between poses: starting, stopping or switching an emote
	 * flows over a third of a second instead of snapping. `start` identifies this play of the emote.
	 */
	public static float animate(Rig r, Emote e, long start, float t, float idleTime, float lookYaw, float lookPitch) {
		if (r.head == null || r.rightArm == null || r.leftArm == null) return 0;
		String key = e == null ? "" : e.id + "@" + start;
		long now = System.nanoTime();
		if (!key.equals(r.key)) {
			if (r.hasLast) {
				System.arraycopy(r.last, 0, r.from, 0, 36);
				r.fromSpin = r.lastSpin % 360f;
				r.blendStart = now;
			}
			r.key = key;
		}
		float spin = pose(r, e, t, idleTime, lookYaw, lookPitch);
		float b = r.blendStart == 0 ? 1f : Math.min(1f, (now - r.blendStart) / 1e9f / BLEND_SECONDS);
		if (b < 1f) {
			float k = b * b * (3 - 2 * b); // smoothstep
			r.read(r.cur);
			for (int i = 0; i < 36; i++) r.cur[i] = r.from[i] + (r.cur[i] - r.from[i]) * k;
			r.write(r.cur);
			spin = r.fromSpin + (spin - r.fromSpin) * k;
		}
		r.read(r.last);
		r.lastSpin = spin;
		r.hasLast = true;
		return spin;
	}

	/** Bouncy knees and a little hip sway, so arm-only emotes look alive. */
	private static void weight(Rig r, float t, float amount) {
		float s = sin(t * 2f * (float) Math.PI * 0.9f);
		r.lift(-Math.abs(s) * 0.5f * amount);
		if (r.body != null) r.body.zRot += s * 0.035f * amount;
		r.head.zRot -= s * 0.04f * amount;
		r.rightLeg.xRot += -0.08f * Math.max(0, s) * amount;
		r.leftLeg.xRot += -0.08f * Math.max(0, -s) * amount;
	}

	/** Result of posing: extra spin around the vertical axis, in degrees. */
	public static float pose(Rig r, Emote e, float t, float idleTime, float lookYaw, float lookPitch) {
		if (r.head == null || r.rightArm == null || r.leftArm == null) return 0;
		if (e == null) {
			idle(r, idleTime, lookYaw, lookPitch);
			return 0;
		}
		float pi = (float) Math.PI;
		float beat = t * 2f * pi * 1.1f; // ~132 bpm
		switch (e) {
			case WAVE -> {
				idle(r, idleTime, lookYaw * 0.5f, lookPitch);
				r.rightArm.xRot = -2.6f;
				r.rightArm.zRot = 0.35f + 0.45f * sin(t * 2f * pi * 2.2f);
				r.rightArm.yRot = -0.15f * sin(t * 2f * pi * 2.2f);
				r.head.zRot = -0.08f;
				r.leftArm.zRot = -0.12f;
				weight(r, t, 0.8f);
			}
			case GROOVE -> {
				float s = sin(beat);
				r.lift(-Math.abs(s) * 1.2f);
				r.body.zRot = s * 0.10f;
				r.head.zRot = -s * 0.12f;
				r.head.xRot = 0.10f * Math.abs(s);
				r.rightArm.xRot = -0.9f - 0.6f * s;
				r.leftArm.xRot = -0.9f + 0.6f * s;
				r.rightArm.zRot = 0.25f;
				r.leftArm.zRot = -0.25f;
				r.rightLeg.xRot = 0.25f * s;
				r.leftLeg.xRot = -0.25f * s;
			}
			case SIDE_SHUFFLE -> {
				// arms swing across together while the hips sway the other way, two bounces per swing
				float s = sin(beat * 0.5f);
				float bounce = Math.abs(sin(beat));
				r.lift(-bounce * 1.4f);
				r.shift(s * 1.2f);
				r.body.zRot = -s * 0.12f;
				r.head.zRot = s * 0.10f;
				r.rightArm.xRot = -0.35f;
				r.leftArm.xRot = -0.35f;
				r.rightArm.zRot = 0.15f + s * 0.75f;
				r.leftArm.zRot = -0.15f + s * 0.75f;
				r.rightArm.yRot = s * 0.25f;
				r.leftArm.yRot = s * 0.25f;
				r.rightLeg.zRot = 0.08f - s * 0.18f;
				r.leftLeg.zRot = -0.08f - s * 0.18f;
				r.rightLeg.xRot = -0.25f * bounce * (s > 0 ? 1 : 0);
				r.leftLeg.xRot = -0.25f * bounce * (s < 0 ? 1 : 0);
			}
			case SPIN -> {
				float p = Math.min(1f, t / 1.6f);
				float eased = p < 0.5f ? 2 * p * p : 1 - (float) Math.pow(-2 * p + 2, 2) / 2;
				r.rightArm.zRot = 1.45f;
				r.leftArm.zRot = -1.45f;
				r.lift(-sin(p * pi) * 2.5f);
				r.rightLeg.zRot = 0.12f * sin(p * pi);
				r.leftLeg.zRot = -0.12f * sin(p * pi);
				return eased * 360f;
			}
			case CHEER -> {
				float s = sin(beat * 1.2f);
				r.lift(-Math.max(0, s) * 2.2f);
				r.rightArm.xRot = -2.9f + 0.25f * s;
				r.leftArm.xRot = -2.9f - 0.25f * s;
				r.rightArm.zRot = 0.35f;
				r.leftArm.zRot = -0.35f;
				r.head.xRot = -0.25f;
			}
			case DAB -> {
				float p = Math.min(1f, t / 0.25f);
				r.head.xRot = 0.55f * p;
				r.head.yRot = -0.55f * p;
				r.body.yRot = -0.15f * p;
				r.rightArm.xRot = -1.35f * p;
				r.rightArm.yRot = -0.9f * p;
				r.rightArm.zRot = 1.05f * p;
				r.leftArm.xRot = -1.65f * p;
				r.leftArm.yRot = 0.35f * p;
				r.leftArm.zRot = -1.1f * p;
			}
			case ROBOT -> {
				int step = (int) (t * 4) % 8; // snappy, stepped poses
				float[][] poses = {
					{-1.57f, 0, 0, 0}, {-1.57f, -1.57f, 0.3f, 0}, {0, -1.57f, 0, -0.3f}, {0, 0, 0, 0},
					{-1.57f, 0, -0.3f, 0}, {-0.8f, -0.8f, 0, 0}, {0, -1.57f, 0.3f, 0.3f}, {-1.57f, -1.57f, 0, 0}};
				float[] q = poses[step];
				r.rightArm.xRot = q[0];
				r.leftArm.xRot = q[1];
				r.head.yRot = q[2];
				r.body.yRot = q[3] * 0.5f;
				r.rightArm.zRot = 0.05f;
				r.leftArm.zRot = -0.05f;
			}
			case HYPE -> {
				float jump = Math.max(0, sin(beat));
				r.lift(-jump * 3.0f);
				r.rightArm.xRot = -2.4f * jump - 0.3f;
				r.leftArm.xRot = -2.4f * jump - 0.3f;
				r.rightArm.zRot = 0.5f * jump;
				r.leftArm.zRot = -0.5f * jump;
				r.rightLeg.xRot = 0.35f * jump;
				r.leftLeg.xRot = 0.35f * jump;
				r.rightLeg.zRot = 0.15f * jump;
				r.leftLeg.zRot = -0.15f * jump;
			}
			case CLAP -> {
				float s = Math.abs(sin(t * 2f * pi * 1.8f));
				r.rightArm.xRot = -1.25f;
				r.leftArm.xRot = -1.25f;
				r.rightArm.yRot = -0.55f * s;
				r.leftArm.yRot = 0.55f * s;
				r.rightArm.zRot = -0.1f;
				r.leftArm.zRot = 0.1f;
				r.head.xRot = 0.1f;
				r.lift(-s * 0.6f);
				weight(r, t, 1f);
			}
			case BOW -> {
				float p = t < 0.4f ? t / 0.4f : t > 1.9f ? Math.max(0, 1 - (t - 1.9f) / 0.4f) : 1f;
				r.body.xRot = 0.55f * p;
				r.head.xRot = 0.5f * p;
				r.lift(1.6f * p);
				r.head.z -= 2.5f * p;
				r.rightArm.xRot = -0.3f * p;
				r.rightArm.zRot = -0.5f * p; // hand to chest
				r.leftArm.xRot = 0.35f * p;
				r.leftArm.zRot = -0.15f;
			}
			case SALUTE -> {
				float p = Math.min(1f, t / 0.3f);
				r.rightArm.xRot = -2.35f * p;
				r.rightArm.yRot = -0.55f * p;
				r.rightArm.zRot = -0.25f * p;
				r.head.xRot = -0.05f;
				r.leftArm.zRot = -0.03f;
				r.body.xRot = -0.04f * p; // stand tall
			}
			case CHILL -> { // sit down and lean back
				float p = Math.min(1f, t / 0.5f);
				float b = sin(t * 1.3f);
				r.lift(9f * p);
				r.rightLeg.xRot = -1.45f * p;
				r.leftLeg.xRot = -1.35f * p;
				r.rightLeg.yRot = 0.15f * p;
				r.leftLeg.yRot = -0.15f * p;
				r.body.xRot = -0.15f * p;
				r.rightArm.xRot = 0.5f * p;
				r.leftArm.xRot = 0.5f * p;
				r.rightArm.zRot = 0.3f * p;
				r.leftArm.zRot = -0.3f * p;
				r.head.xRot = -0.1f + 0.05f * b;
				r.head.yRot = 0.3f * sin(t * 0.4f);
			}
			case AIR_GUITAR -> {
				float strum = sin(beat * 2f);
				float s = sin(beat * 0.5f);
				r.lift(-Math.abs(sin(beat)) * 1.0f);
				r.body.zRot = s * 0.08f;
				r.leftArm.xRot = -1.0f;
				r.leftArm.yRot = 0.6f;
				r.leftArm.zRot = -0.3f;
				r.rightArm.xRot = -0.7f + 0.35f * strum;
				r.rightArm.yRot = -0.45f;
				r.head.xRot = 0.15f + 0.15f * Math.abs(sin(beat));
				r.rightLeg.xRot = -0.15f * Math.max(0, s);
			}
			case HEAD_BANG -> {
				float s = sin(beat * 1.5f);
				r.head.xRot = 0.15f + 0.45f * Math.max(0, s);
				r.body.xRot = 0.1f * Math.max(0, s);
				r.rightArm.xRot = -2.6f + 0.3f * s;
				r.rightArm.zRot = 0.3f;
				r.leftArm.xRot = -0.3f;
				r.lift(-Math.max(0, -s) * 0.8f);
			}
			case FLEX -> {
				float p = Math.min(1f, t / 0.35f);
				float pulse = 0.08f * sin(t * 2f * pi * 1.5f);
				r.rightArm.zRot = (1.55f + pulse) * p;
				r.leftArm.zRot = -(1.55f + pulse) * p;
				r.rightArm.xRot = -0.35f * p;
				r.leftArm.xRot = -0.35f * p;
				r.rightArm.yRot = 0.6f * p;
				r.leftArm.yRot = -0.6f * p;
				r.head.xRot = -0.15f * p;
				r.head.yRot = 0.35f * sin(t * 1.4f) * p;
			}
			case DISCO -> {
				int side = ((int) (t * 1.1f * 2)) % 2; // point up one side, then down across the other
				float s = sin(beat);
				r.lift(-Math.abs(s) * 0.9f);
				r.body.yRot = side == 0 ? 0.2f : -0.2f;
				r.rightArm.xRot = side == 0 ? -2.7f : -0.2f;
				r.rightArm.zRot = side == 0 ? 0.6f : -0.4f;
				r.leftArm.xRot = side == 0 ? -0.2f : -2.7f;
				r.leftArm.zRot = side == 0 ? 0.4f : -0.6f;
				r.rightLeg.zRot = 0.12f;
				r.leftLeg.zRot = -0.12f;
				r.rightLeg.xRot = side == 0 ? -0.2f : 0.1f;
				r.leftLeg.xRot = side == 0 ? 0.1f : -0.2f;
				r.head.zRot = side == 0 ? -0.1f : 0.1f;
			}
			case SHRUG -> {
				float p = t < 0.3f ? t / 0.3f : t > 1.6f ? Math.max(0, 1 - (t - 1.6f) / 0.4f) : 1f;
				r.rightArm.xRot = -0.9f * p;
				r.leftArm.xRot = -0.9f * p;
				r.rightArm.zRot = -0.5f * p;
				r.leftArm.zRot = 0.5f * p;
				r.rightArm.yRot = 0.7f * p;
				r.leftArm.yRot = -0.7f * p;
				r.head.zRot = 0.18f * p;
				r.head.xRot = -0.08f * p;
				r.lift(-0.8f * p);
				r.rightLeg.zRot = 0.06f * p;
				r.leftLeg.zRot = -0.06f * p;
			}
			case FACEPALM -> {
				float p = Math.min(1f, t / 0.25f);
				float shake = t > 0.4f ? 0.12f * sin(t * 9f) * Math.max(0, 1 - (t - 0.4f) / 1.5f) : 0;
				r.head.xRot = 0.35f * p;
				r.head.yRot = shake;
				r.rightArm.xRot = -2.2f * p;
				r.rightArm.yRot = -0.55f * p;
				r.rightArm.zRot = 0.35f * p;
				r.body.xRot = 0.1f * p;
			}
			case JUMPING_JACKS -> {
				float s = Math.abs(sin(beat * 0.9f));
				r.lift(-s * 2.5f);
				r.rightArm.zRot = 0.1f + 2.7f * s;
				r.leftArm.zRot = -0.1f - 2.7f * s;
				r.rightLeg.zRot = 0.35f * s;
				r.leftLeg.zRot = -0.35f * s;
			}
			case FIST_PUMP -> {
				float s = Math.max(0, sin(beat * 1.3f));
				r.rightArm.xRot = -2.5f - 0.5f * s;
				r.rightArm.zRot = 0.2f;
				r.leftArm.xRot = -0.4f;
				r.leftArm.zRot = -0.25f;
				r.head.xRot = -0.25f * s;
				r.lift(-s * 1.4f);
				r.rightLeg.xRot = -0.3f * s;
			}
			case ZOMBIE -> {
				float s = sin(t * 2f * pi * 0.7f);
				r.rightArm.xRot = -1.5f + 0.08f * s;
				r.leftArm.xRot = -1.5f - 0.08f * s;
				r.head.zRot = 0.25f;
				r.head.xRot = 0.2f;
				r.body.zRot = 0.05f * s;
				r.rightLeg.xRot = 0.45f * s;
				r.leftLeg.xRot = -0.45f * s;
				r.lift(-Math.abs(s) * 0.5f);
			}
			case LAUGH -> {
				float s = sin(t * 2f * pi * 3f);
				float p = Math.min(1f, t / 0.3f);
				r.head.xRot = -0.35f * p + 0.08f * s;
				r.body.xRot = -0.08f * p;
				r.rightArm.xRot = -0.6f * p;
				r.leftArm.xRot = -0.6f * p;
				r.rightArm.yRot = -0.5f * p;
				r.leftArm.yRot = 0.5f * p;
				r.lift(-Math.abs(s) * 0.6f);
				r.body.zRot = 0.05f * s;
				r.rightLeg.xRot = -0.12f * Math.abs(s);
			}
			case SPRINKLER -> { // one hand behind the head, the other arm ticks across in steps
				int step = (int) (t * 4) % 8;
				float sweep = step < 6 ? -0.9f + step * 0.3f : 0.6f - (step - 6) * 0.75f;
				r.leftArm.xRot = -2.6f;
				r.leftArm.zRot = -0.6f;
				r.leftArm.yRot = 0.8f;
				r.rightArm.xRot = -1.55f;
				r.rightArm.yRot = sweep;
				r.body.yRot = sweep * 0.35f;
				r.rightLeg.xRot = -0.25f;
				r.lift(-Math.abs(sin(beat)) * 0.8f);
			}
			case THUMBS_UP -> {
				float p = Math.min(1f, t / 0.25f);
				r.rightArm.xRot = -1.45f * p;
				r.rightArm.yRot = -0.25f * p;
				r.head.xRot = -0.1f * p;
				r.head.zRot = -0.1f * p;
				r.lift(-0.5f * Math.abs(sin(t * 6f)) * p);
				r.leftArm.zRot = -0.1f;
				weight(r, t, 0.6f);
			}
			case POINT -> {
				float p = Math.min(1f, t / 0.2f);
				r.rightArm.xRot = -1.55f * p;
				r.rightArm.yRot = 0.15f * p;
				r.leftArm.zRot = -0.25f;
				r.leftArm.xRot = 0.3f * p;
				r.head.xRot = -0.05f;
				r.head.yRot = 0.1f * p;
				r.body.yRot = -0.1f * p;
				r.rightLeg.xRot = -0.15f * p; // lean into the point
				weight(r, t, 0.4f);
			}
			case HEART_HANDS -> {
				float p = Math.min(1f, t / 0.35f);
				float b = 0.05f * sin(t * 5f);
				r.rightArm.xRot = (-2.75f + b) * p;
				r.leftArm.xRot = (-2.75f + b) * p;
				r.rightArm.zRot = -0.45f * p;
				r.leftArm.zRot = 0.45f * p;
				r.head.zRot = 0.12f * sin(t * 2f);
				r.lift(-0.6f * Math.abs(sin(t * 3f)));
				r.body.zRot = 0.04f * sin(t * 2f);
				r.rightLeg.xRot = -0.1f * Math.max(0, sin(t * 3f));
			}
			case MEDITATE -> {
				float p = Math.min(1f, t / 0.6f);
				float breathe = sin(t * 1.2f);
				r.lift(10f * p - 0.3f * breathe);
				r.rightLeg.xRot = -1.45f * p;
				r.leftLeg.xRot = -1.45f * p;
				r.rightLeg.yRot = 0.7f * p;
				r.leftLeg.yRot = -0.7f * p;
				r.rightArm.zRot = 0.7f * p;
				r.leftArm.zRot = -0.7f * p;
				r.rightArm.xRot = -0.3f * p;
				r.leftArm.xRot = -0.3f * p;
				r.head.xRot = 0.15f * p;
			}
			case SWIM -> {
				float s = sin(beat * 0.8f), c = (float) Math.cos(beat * 0.8f);
				r.rightArm.xRot = -1.6f + 1.3f * s;
				r.leftArm.xRot = -1.6f - 1.3f * s;
				r.rightArm.zRot = 0.3f;
				r.leftArm.zRot = -0.3f;
				r.body.xRot = 0.15f;
				r.head.yRot = 0.35f * c;
				r.lift(-Math.abs(c) * 0.5f);
			}
			case BOXING -> {
				float s = sin(beat * 1.5f);
				boolean right = s > 0;
				r.rightArm.xRot = right ? -1.55f * Math.abs(s) - 0.6f : -0.9f;
				r.leftArm.xRot = !right ? -1.55f * Math.abs(s) - 0.6f : -0.9f;
				r.rightArm.yRot = -0.25f;
				r.leftArm.yRot = 0.25f;
				r.body.yRot = 0.2f * s;
				r.head.xRot = 0.15f;
				r.rightLeg.xRot = -0.2f;
				r.leftLeg.xRot = 0.2f;
				r.lift(-Math.abs(sin(beat * 3f)) * 0.6f);
			}
			case KARATE -> {
				float k = t % 1.2f;
				float kick = k < 0.25f ? k / 0.25f : k < 0.5f ? 1f : Math.max(0, 1 - (k - 0.5f) / 0.3f);
				r.rightLeg.xRot = -1.45f * kick;
				r.rightArm.xRot = -1.5f;
				r.rightArm.yRot = -0.5f;
				r.leftArm.xRot = -1.1f;
				r.leftArm.yRot = 0.6f;
				r.body.xRot = -0.1f * kick;
				r.head.xRot = -0.05f;
			}
			case CHICKEN -> {
				float s = Math.abs(sin(beat * 2f));
				r.rightArm.zRot = 0.2f + 0.7f * s;
				r.leftArm.zRot = -0.2f - 0.7f * s;
				r.rightArm.xRot = 0.3f;
				r.leftArm.xRot = 0.3f;
				r.head.z = -1.5f * sin(beat);
				r.head.xRot = 0.2f * sin(beat);
				r.rightLeg.xRot = -0.3f * Math.max(0, sin(beat * 0.5f));
				r.leftLeg.xRot = -0.3f * Math.max(0, -sin(beat * 0.5f));
			}
			case TANTRUM -> {
				float s = sin(beat * 1.8f);
				r.rightArm.xRot = 0.2f + 0.6f * s;
				r.leftArm.xRot = 0.2f - 0.6f * s;
				r.rightArm.zRot = 0.2f;
				r.leftArm.zRot = -0.2f;
				r.rightLeg.xRot = -0.5f * Math.max(0, s);
				r.leftLeg.xRot = -0.5f * Math.max(0, -s);
				r.head.xRot = 0.3f;
				r.head.yRot = 0.3f * s;
				r.lift(-Math.abs(s) * 0.8f);
			}
			case WINDMILL -> {
				float a = beat * 0.75f;
				r.rightArm.xRot = -a % (2 * pi);
				r.leftArm.xRot = -0.3f;
				r.leftArm.zRot = -0.3f;
				r.head.xRot = 0.2f + 0.15f * Math.abs(sin(a));
				r.rightLeg.zRot = 0.15f;
				r.leftLeg.zRot = -0.15f;
				r.lift(-Math.abs(sin(a)) * 0.8f);
			}
			case CONDUCTOR -> {
				float s = sin(beat * 0.5f), c = (float) Math.cos(beat * 0.5f);
				r.rightArm.xRot = -1.9f + 0.5f * s;
				r.rightArm.yRot = -0.4f * c;
				r.leftArm.xRot = -1.7f - 0.4f * s;
				r.leftArm.yRot = 0.4f * c;
				r.head.xRot = -0.1f + 0.1f * s;
				r.body.yRot = 0.1f * c;
			}
			case SLEEPY -> {
				float nod = Math.max(0, sin(t * 0.9f));
				float yawn = t % 6 < 1.5f ? sin((t % 6) / 1.5f * pi) : 0;
				r.head.xRot = 0.5f * nod - 0.4f * yawn;
				r.rightArm.xRot = -2.6f * yawn;
				r.rightArm.zRot = 0.3f * yawn;
				r.leftArm.zRot = -0.05f;
				r.body.zRot = 0.04f * sin(t * 0.7f);
			}
			case TREE_POSE -> {
				float p = Math.min(1f, t / 0.6f);
				float sway = 0.04f * sin(t * 1.1f);
				r.rightLeg.xRot = -0.6f * p;
				r.rightLeg.zRot = 1.0f * p;
				r.rightLeg.yRot = 0.4f * p;
				r.rightArm.xRot = -3.0f * p;
				r.leftArm.xRot = -3.0f * p;
				r.rightArm.zRot = -0.15f * p;
				r.leftArm.zRot = 0.15f * p;
				r.body.zRot = sway;
				r.head.zRot = sway;
			}
			case RUN_IN_PLACE -> {
				float s = sin(beat * 1.6f);
				r.rightArm.xRot = 0.9f * s;
				r.leftArm.xRot = -0.9f * s;
				r.rightLeg.xRot = -0.9f * Math.max(0, s);
				r.leftLeg.xRot = -0.9f * Math.max(0, -s);
				r.body.xRot = 0.1f;
				r.lift(-Math.abs(s) * 1.2f);
			}
			case BIG_WAVE -> {
				float s = sin(t * 2f * pi * 1.4f);
				r.rightArm.xRot = -2.8f;
				r.leftArm.xRot = -2.8f;
				r.rightArm.zRot = 0.4f + 0.5f * s;
				r.leftArm.zRot = -0.4f + 0.5f * s;
				r.body.zRot = 0.08f * s;
				r.lift(-Math.abs(s) * 1.0f);
			}
			case SKIP_ROPE -> {
				float jump = Math.max(0, sin(beat * 1.2f));
				float a = beat * 1.2f;
				r.lift(-jump * 3.2f);
				r.rightArm.zRot = 0.5f;
				r.leftArm.zRot = -0.5f;
				r.rightArm.xRot = -0.4f + 0.4f * (float) Math.cos(a);
				r.leftArm.xRot = -0.4f + 0.4f * (float) Math.cos(a);
				r.rightLeg.xRot = 0.15f * jump;
				r.leftLeg.xRot = 0.15f * jump;
			}
			case WIGGLE -> {
				float s = sin(beat * 1.4f);
				r.shift(s * 1.4f);
				r.body.zRot = -s * 0.14f;
				r.head.zRot = s * 0.16f;
				r.rightArm.zRot = 0.5f + 0.4f * s;
				r.leftArm.zRot = -0.5f + 0.4f * s;
				r.rightArm.xRot = -0.3f;
				r.leftArm.xRot = -0.3f;
				r.rightLeg.zRot = 0.1f - s * 0.12f;
				r.leftLeg.zRot = -0.1f - s * 0.12f;
				r.lift(-Math.abs(s) * 0.6f);
			}
			case HELICOPTER -> {
				// one arm whirls over your head while you slowly turn
				float a = t * 2f * pi * 1.6f;
				r.rightArm.xRot = -2.9f + 0.25f * sin(a);
				r.rightArm.zRot = 0.2f + 0.45f * (float) Math.cos(a);
				r.leftArm.zRot = -0.5f;
				r.leftArm.xRot = -0.3f;
				r.head.xRot = -0.25f;
				weight(r, t, 0.6f);
				return (t * 70f) % 360f;
			}
			case POGO -> {
				float jump = Math.abs(sin(beat * 0.9f));
				r.lift(-jump * 4f);
				r.rightArm.xRot = -2.8f;
				r.leftArm.xRot = -2.8f;
				r.rightArm.zRot = 0.15f + 0.15f * jump;
				r.leftArm.zRot = -0.15f - 0.15f * jump;
				r.rightLeg.xRot = 0.1f * jump;
				r.leftLeg.xRot = 0.1f * jump;
				r.head.xRot = -0.2f * jump;
			}
			case TWIST -> {
				float s = sin(beat);
				r.body.yRot = 0.45f * s;
				r.head.yRot = -0.2f * s;
				r.rightArm.xRot = -0.7f;
				r.leftArm.xRot = -0.7f;
				r.rightArm.yRot = -0.5f * s;
				r.leftArm.yRot = -0.5f * s;
				r.rightLeg.yRot = -0.35f * s;
				r.leftLeg.yRot = -0.35f * s;
				r.lift(0.6f + 0.6f * Math.abs(s));
			}
			case PENGUIN -> {
				float s = sin(beat * 0.9f);
				r.rightArm.zRot = 0.55f + 0.2f * Math.abs(s);
				r.leftArm.zRot = -0.55f - 0.2f * Math.abs(s);
				r.body.zRot = 0.14f * s;
				r.head.zRot = 0.12f * s;
				r.rightLeg.zRot = 0.08f + 0.1f * Math.max(0, s);
				r.leftLeg.zRot = -0.08f + 0.1f * Math.min(0, s);
				r.shift(s * 0.8f);
				r.lift(-Math.abs(s) * 0.5f);
			}
			case CELEBRATE -> {
				float s = sin(beat * 1.3f);
				boolean right = ((int) (t * 2.6f)) % 2 == 0;
				r.lift(-Math.max(0, s) * 2.6f);
				(right ? r.rightArm : r.leftArm).xRot = -2.9f;
				(right ? r.rightArm : r.leftArm).zRot = right ? 0.3f : -0.3f;
				(right ? r.leftArm : r.rightArm).xRot = -0.9f - 0.4f * Math.abs(s);
				r.head.xRot = -0.25f;
				r.rightLeg.xRot = -0.2f * Math.max(0, s);
				r.leftLeg.xRot = 0.2f * Math.max(0, s);
			}
			case SLIDE -> {
				// gliding backwards: one foot slides back while the other stays flat
				float s = sin(beat * 0.8f);
				r.rightLeg.xRot = 0.45f * Math.max(0, s);
				r.leftLeg.xRot = 0.45f * Math.max(0, -s);
				r.body.xRot = -0.06f;
				r.rightArm.xRot = 0.35f * s;
				r.leftArm.xRot = -0.35f * s;
				r.head.xRot = -0.1f;
				r.lift(-Math.abs(s) * 0.4f);
			}
		}
		return 0;
	}

	/** Standing in the lobby: breathing, a little arm sway, and looking at your cursor. */
	static void idle(Rig r, float t, float lookYaw, float lookPitch) {
		float breathe = sin(t * 0.9f);
		r.rightArm.zRot = 0.07f + 0.04f * breathe;
		r.leftArm.zRot = -0.07f - 0.04f * breathe;
		r.rightArm.xRot = 0.04f * sin(t * 0.6f);
		r.leftArm.xRot = -0.04f * sin(t * 0.6f);
		r.head.yRot = lookYaw;
		r.head.xRot = lookPitch;
		if (r.body != null) r.body.yRot = lookYaw * 0.15f;
	}

	private static float sin(float a) { return (float) Math.sin(a); }
}
