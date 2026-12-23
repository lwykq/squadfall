package dev.squadlobby.client.mixin;

import dev.squadlobby.client.MainMenuDetector;
import dev.squadlobby.client.SquadLobbyClient;
import dev.squadlobby.client.screen.LobbyScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Makes the lobby THE main menu, whichever client you play on. Main menus arrive as:
 *  - setScreen(new TitleScreen())  (vanilla: game start, some quit paths)
 *  - setScreen(null) while not in a world  (Gui would build a TitleScreen itself)
 *  - another client's own main menu (Lunar, OneClient, ...) - see {@link MainMenuDetector}
 */
@Mixin(Gui.class)
public abstract class GuiMixin {
	@Shadow public abstract Screen screen();

	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen squadlobby$useLobby(Screen screen) {
		boolean noWorld = Minecraft.getInstance().level == null;
		if (!noWorld || screen instanceof LobbyScreen) return screen;
		if (screen != null) {
			SquadLobbyClient.noteMenu(screen);
			MainMenuDetector.noteOpened(screen, screen());
		}

		boolean toTitle = screen == null || MainMenuDetector.isMainMenu(screen);
		if (!toTitle) return screen;
		if (SquadLobbyClient.classicMenu) {
			// "Classic menu": keep the normal menu (it gets a BACK TO SQUADFALL button, see ScreenFallbackMixin)
			return screen != null ? screen : new net.minecraft.client.gui.screens.TitleScreen();
		}
		if (screen != null && MainMenuDetector.isClientMenu(screen)) {
			// Another client's menu: let it open, then move to the lobby next tick, the same way the
			// client sees it when you press one of its buttons (so Lunar hides its web overlay).
			SquadLobbyClient.swapToLobbyFrom(screen);
			return screen;
		}
		return new LobbyScreen();
	}
}
