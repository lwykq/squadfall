package dev.squadlobby.client.mixin;

import dev.squadlobby.client.party.InGame;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** /sf... chat commands (squad chat, messages, invites) are handled by Squadfall and never sent to the server. */
@Mixin(ClientPacketListener.class)
public abstract class SquadCommandMixin {
	@Inject(method = "sendCommand", at = @At("HEAD"), cancellable = true)
	private void squadlobby$command(String command, CallbackInfo ci) {
		if (InGame.handleCommand(command)) ci.cancel();
	}

	/** Clicking [JOIN] / [ACCEPT] in chat runs the command this way. */
	@Inject(method = "sendUnattendedCommand", at = @At("HEAD"), cancellable = true)
	private void squadlobby$clickedCommand(String command, Screen screenAfterCommand, CallbackInfo ci) {
		if (InGame.handleCommand(command)) ci.cancel();
	}
}
