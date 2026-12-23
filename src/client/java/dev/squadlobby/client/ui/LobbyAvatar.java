package dev.squadlobby.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * A lobby character: the player model standing on a glowing pad, breathing, looking at your
 * cursor, and playing emotes. Drag to turn it around, like the vanilla skin preview.
 */
public class LobbyAvatar extends AbstractWidget {
	private static final float FIT = 0.80f; // leaves headroom for raised arms and jumps
	private final Model.Simple wide, slim;
	private final Emotes.Rig wideRig, slimRig;
	private final Supplier<PlayerSkin> skin;
	private Supplier<String> emote = () -> "";
	private LongSupplier emoteStart = () -> 0;
	private final float seed;
	private float rotX = -4f, rotY = 26f;
	private boolean pad = true;
	private java.util.function.IntSupplier glow = () -> 0;
	private boolean followMouse = true;
	private float yaw, pitch;
	private long lastFrame;

	/** false = this character looks around on its own instead of following your cursor (squadmates). */
	public LobbyAvatar followMouse(boolean f) { this.followMouse = f; return this; }

	/** Reuse this character in a new spot/size (no model rebuild, so no hitch when the lobby re-lays out). */
	public LobbyAvatar place(int x, int y, int w, int h) {
		setPosition(x, y);
		setWidth(w);
		setHeight(h);
		return this;
	}

	private LobbyAvatar(int w, int h, Supplier<PlayerSkin> skin) {
		super(0, 0, w, h, CommonComponents.EMPTY);
		var models = Minecraft.getInstance().getEntityModels();
		wide = new Model.Simple(models.bakeLayer(ModelLayers.PLAYER), RenderTypes::entityTranslucent);
		slim = new Model.Simple(models.bakeLayer(ModelLayers.PLAYER_SLIM), RenderTypes::entityTranslucent);
		wideRig = new Emotes.Rig(wide.root());
		slimRig = new Emotes.Rig(slim.root());
		this.skin = skin;
		this.seed = (float) (Math.random() * 100);
	}

	/** Null if the game hasn't loaded player models yet (some clients open menus early); retry later. */
	public static @Nullable LobbyAvatar create(int w, int h, Supplier<PlayerSkin> skin) {
		try {
			return new LobbyAvatar(w, h, skin);
		} catch (RuntimeException notReadyYet) {
			return null;
		}
	}

	public LobbyAvatar emote(Supplier<String> id, LongSupplier startMillis) {
		this.emote = id;
		this.emoteStart = startMillis;
		return this;
	}

	public LobbyAvatar facing(float yaw) { this.rotY = yaw; return this; }
	public LobbyAvatar pad(boolean pad) { this.pad = pad; return this; }
	/** Colour of the pad glow (e.g. green when ready); 0 = theme accent. */
	public LobbyAvatar glow(java.util.function.IntSupplier argb) { this.glow = argb; return this; }

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		int x = getX(), y = getY(), w = getWidth(), h = getHeight();
		long now = System.currentTimeMillis();
		float idleT = now / 1000f + seed;

		if (pad) drawPad(g, x + w / 2, getBottom(), w, idleT);

		PlayerSkin s = skin.get();
		boolean isSlim = s.model() == PlayerModelType.SLIM;
		Model.Simple model = isSlim ? slim : wide;
		Emotes.Rig rig = isSlim ? slimRig : wideRig;
		model.resetPose();

		Emotes.Emote e = Emotes.Emote.byId(emote.get());
		float t = (now - emoteStart.getAsLong()) / 1000f;
		if (e != null && e.durationMs > 0 && t * 1000 > e.durationMs) e = null; // finished
		// where the head wants to look: your character follows your cursor, squadmates glance around
		float targetYaw, targetPitch;
		if (followMouse && mouseX >= 0) {
			float cx = x + w / 2f, cy = y + h * 0.25f;
			targetYaw = -Mth.clamp((mouseX - cx) / 220f, -0.8f, 0.8f);
			targetPitch = Mth.clamp((mouseY - cy) / 500f, -0.25f, 0.2f);
		} else {
			targetYaw = 0.45f * (float) Math.sin(idleT * 0.23f) + 0.2f * (float) Math.sin(idleT * 0.61f);
			targetPitch = 0.08f * (float) Math.sin(idleT * 0.37f);
		}
		// ease toward it so the head never snaps
		float dt = lastFrame == 0 ? 0 : Math.min(0.1f, (now - lastFrame) / 1000f);
		lastFrame = now;
		float k = 1f - (float) Math.exp(-dt * 6f);
		yaw += (targetYaw - yaw) * k;
		pitch += (targetPitch - pitch) * k;
		float spin = Emotes.animate(rig, e, emoteStart.getAsLong(), Math.max(0, t), idleT, yaw, pitch);

		// slow idle turn so the character never looks frozen (paused while emoting)
		float sway = e == null ? 7f * (float) Math.sin(idleT * 0.27f) : 0f;
		float scale = FIT * h / 2.125f;
		g.skin(model, s.body().texturePath(), scale, rotX, rotY + sway + spin, -1.0625f, x, y, getRight(), getBottom());
	}

	private void drawPad(GuiGraphicsExtractor g, int cx, int feetY, int w, float t) {
		int gc = glow.getAsInt();
		int color = gc != 0 ? gc : Theme.ACCENT;
		int rgb = color & 0xFFFFFF;
		int rx = Math.max(10, (int) (w * 0.42f));
		int ry = Math.max(3, rx / 4);
		int cy = feetY - ry / 2;
		float pulse = 0.75f + 0.25f * (float) Math.sin(t * 2.2f);
		// soft light rising from the pad
		int beamW = (int) (rx * 0.9f);
		g.fillGradient(cx - beamW, feetY - (int) (getHeight() * 0.55f), cx + beamW, cy, 0x00000000, ((int) (0x22 * pulse) << 24) | rgb);
		// pad: filled ellipse, brighter rim
		for (int dy = -ry; dy <= ry; dy++) {
			float f = 1f - (dy * dy) / (float) (ry * ry);
			int half = (int) (rx * Math.sqrt(Math.max(0, f)));
			int a = (int) ((dy < 0 ? 0x50 : 0x70) * pulse);
			g.fill(cx - half, cy + dy, cx + half, cy + dy + 1, (a << 24) | (dy > ry / 2 ? 0x000000 : rgb));
		}
		// rim highlight
		for (int i = 0; i < 48; i++) {
			double a = i * Math.PI * 2 / 48;
			int px = cx + (int) (Math.cos(a) * rx), py = cy + (int) (Math.sin(a) * ry);
			g.fill(px, py, px + 1, py + 1, ((int) (0xC0 * pulse) << 24) | rgb);
		}
		// shadow under the feet
		int sw = rx / 2;
		g.fill(cx - sw, cy - 1, cx + sw, cy + 1, 0x60000000);
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dx, double dy) {
		rotX = Mth.clamp(rotX - (float) dy * 2.5f, -50f, 50f);
		rotY += (float) dx * 2.5f;
	}

	@Override
	public void playDownSound(SoundManager soundManager) {}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {}

	@Override
	public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event) {
		return null;
	}
}
