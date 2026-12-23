package dev.squadlobby.client.mixin;

import dev.squadlobby.client.MainMenuDetector;
import dev.squadlobby.client.screen.LobbyScreen;
import dev.squadlobby.client.ui.LobbyButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Universal fallback for clients we can't recognise automatically (e.g. Feather): if an unknown
 * menu shows up where the main menu would be, it gets a small "Squadfall Lobby" button.
 * One click opens the lobby and remembers that menu, so next time it's replaced automatically.
 */
@Mixin(Screen.class)
public abstract class ScreenFallbackMixin {
	@Shadow public int width;
	@Shadow public int height;

	@Shadow
	protected abstract <T extends GuiEventListener & Renderable & NarratableEntry> T addRenderableWidget(T widget);

	@Inject(method = "init(II)V", at = @At("RETURN"))
	private void squadlobby$fallbackButton(int w, int h, CallbackInfo ci) {
		Screen self = (Screen) (Object) this;
		if (self instanceof net.minecraft.client.gui.screens.PauseScreen pause && pause.showsPauseMenu()) {
			// in a game: the Squadfall menu (squad, chat, friends, messages, settings) from the pause menu
			int unread = Math.max(dev.squadlobby.client.party.PartyClient.totalUnread(), dev.squadlobby.client.ui.Notify.unread());
			int invites = dev.squadlobby.client.party.PartyClient.state().invites().size() + dev.squadlobby.client.party.PartyClient.joinRequests().size();
			String label = "SQUADFALL" + (unread + invites > 0 ? " (" + (unread + invites) + ")" : "");
			var party = dev.squadlobby.client.party.PartyClient.state();
			boolean modePicked = party.inSquad() && !party.party().modeIp().isEmpty();
			// open where you're most likely going: ready-up if the squad picked a mode, else your alerts, else the squad
			dev.squadlobby.client.screen.SquadHubScreen.Tab open = modePicked && !party.meReady() ? dev.squadlobby.client.screen.SquadHubScreen.Tab.PLAY
				: dev.squadlobby.client.ui.Notify.unread() > 0 ? dev.squadlobby.client.screen.SquadHubScreen.Tab.ALERTS : dev.squadlobby.client.screen.SquadHubScreen.Tab.SQUAD;
			LobbyButton sf = addRenderableWidget(new LobbyButton(4, 4, 100, 18, Component.literal(label),
				unread + invites > 0 ? LobbyButton.Style.DANGER : LobbyButton.Style.ACTION,
				btn -> Minecraft.getInstance().gui.setScreen(new dev.squadlobby.client.screen.SquadHubScreen(self, open))).textScale(1f));
			sf.setTooltip(Tooltip.create(Component.literal("Your squad, ready up, alerts, friends and settings")));
			if (modePicked) { // ready up for the squad's next game in one click, right from the pause menu
				int n = party.party().members().size();
				boolean ready = party.meReady();
				LobbyButton r = addRenderableWidget(new LobbyButton(4, 24, 100, 16, Component.literal((ready ? "UNREADY " : "READY UP ") + party.readyCount() + "/" + n),
					ready ? LobbyButton.Style.PANEL : LobbyButton.Style.ACTION, btn -> {
						dev.squadlobby.client.party.PartyClient.setReady(!ready);
						Minecraft.getInstance().gui.setScreen(null);
					}).textScale(1f));
				String mode = party.party().modeName().isEmpty() ? party.party().modeIp() : party.party().modeName();
				r.setTooltip(Tooltip.create(Component.literal(ready ? "Cancel your ready" : "Ready up for " + mode + ": when everyone's ready, the squad drops in together")));
			}
			return;
		}
		if (dev.squadlobby.client.SquadLobbyClient.classicMenu && Minecraft.getInstance().level == null && MainMenuDetector.isMainMenu(self)) {
			// on the classic menu: a way back to the lobby (top-left, clear of Lunar's menu and watermark)
			LobbyButton back = addRenderableWidget(new LobbyButton(4, 4, 118, 18, Component.literal("< BACK TO SQUADFALL"),
				LobbyButton.Style.ACTION, btn -> dev.squadlobby.client.SquadLobbyClient.backToLobby()).textScale(1f));
			back.setTooltip(Tooltip.create(Component.literal("Go back to the Squadfall lobby")));
			return;
		}
		if (!MainMenuDetector.wantsFallbackButton(self)) return;
		LobbyButton b = addRenderableWidget(new LobbyButton(4, height - 20, 104, 16, Component.literal("SQUADFALL LOBBY"),
			LobbyButton.Style.ACTION, btn -> {
				MainMenuDetector.learn(self);
				Minecraft.getInstance().gui.setScreen(new LobbyScreen());
			}).textScale(1f));
		b.setTooltip(Tooltip.create(Component.literal("Use the Squadfall lobby as your main menu from now on")));
	}
}
