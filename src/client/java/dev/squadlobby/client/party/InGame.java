package dev.squadlobby.client.party;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.List;
import java.util.Locale;

/**
 * Squadfall while you're playing: squad chat, private messages, invites and join requests show up
 * in your normal chat (only on your screen, never sent to the server), and these chat commands
 * are handled by Squadfall instead of the server:
 *
 *   /sf                     help
 *   /sfc message            talk to your squad
 *   /sfmsg name message     private message to a friend
 *   /sfinvite name          invite someone to your squad
 *   /sfjoin CODE            join a squad by code (the [JOIN] button in invites)
 *   /sfaccept name          let someone who asked to join in
 *   /sfsquad                who's in your squad
 *   /sfleave                leave your squad
 */
public final class InGame {
	private InGame() {}

	private static Component tag() {
		return Component.literal("[Squadfall] ").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
	}

	private static boolean playing() {
		Minecraft mc = Minecraft.getInstance();
		return mc != null && mc.level != null;
	}

	/** The last line Squadfall put in your game chat (used by the dev tests). */
	public static volatile String lastShown = "";

	private static void show(Component c) {
		lastShown = c.getString();
		Minecraft mc = Minecraft.getInstance();
		mc.execute(() -> {
			if (mc.level != null) mc.gui.hud.getChat().addClientSystemMessage(c);
		});
	}

	private static MutableComponent button(String label, String command, String hover, ChatFormatting color) {
		return Component.literal("[" + label + "]").withStyle(Style.EMPTY.withColor(color).withBold(true)
			.withClickEvent(new ClickEvent.RunCommand(command))
			.withHoverEvent(new HoverEvent.ShowText(Component.literal(hover))));
	}

	static void chatLine(PartyClient.ChatLine line) {
		if (!playing()) return;
		boolean dm = line.name().endsWith("(to you)") || line.name().startsWith("You to");
		// what you chose to see while playing (Squadfall menu > in-game settings)
		if (dm) {
			Social.InGameMessages mode = Social.inGameMessages();
			if (mode == Social.InGameMessages.OFF) return;
			if (mode == Social.InGameMessages.FRIENDS && line.name().endsWith("(to you)")
				&& !Social.isFriend(line.name().substring(0, line.name().length() - " (to you)".length()))) return;
		} else if (!Social.inGameSquadChat()) {
			return;
		}
		MutableComponent m = Component.empty().append(tag());
		if (line.system()) {
			m.append(Component.literal(line.text()).withStyle(ChatFormatting.GRAY));
		} else {
			m.append(Component.literal(line.name() + ": ").withStyle(dm ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GREEN));
			m.append(Component.literal(line.text()).withStyle(ChatFormatting.WHITE));
			if (line.name().endsWith("(to you)")) {
				String from = line.name().substring(0, line.name().length() - " (to you)".length());
				m.append(" ").append(button("REPLY", "/sfopen " + from, "Open your chat with " + from, ChatFormatting.YELLOW));
			}
		}
		show(m);
	}

	/** A grey Squadfall line in your chat (only you see it). */
	public static void note(String text) {
		if (!playing()) return;
		reply(text);
	}

	static void invite(String from, String code, String server) {
		if (!playing()) return;
		boolean hop = server != null && !server.isEmpty() && !server.equalsIgnoreCase(PartyClient.currentServer());
		show(Component.empty().append(tag())
			.append(Component.literal(from + " invited you to their squad ").withStyle(ChatFormatting.WHITE))
			.append(hop
				? button("JOIN", "/sfjoin " + code + " " + server, "Join " + from + "'s squad and go straight to their game (" + server + ")", ChatFormatting.GREEN)
				: button("JOIN", "/sfjoin " + code, "Join " + from + "'s squad (you stay in this game)", ChatFormatting.GREEN)));
	}

	/** Leave this world/server and go straight into another server (no stop in the lobby). */
	public static void hopTo(String server) {
		Minecraft mc = Minecraft.getInstance();
		mc.execute(() -> {
			if (server.equalsIgnoreCase(PartyClient.currentServer())) { reply("You're already on " + server); return; }
			if (mc.level != null) mc.disconnectFromWorld(Component.literal("Joining your squad"));
			dev.squadlobby.client.modes.ServerModes.connectTo(new dev.squadlobby.client.screen.LobbyScreen(), server, server);
		});
	}

	static void joinRequest(String from) {
		if (!playing()) return;
		show(Component.empty().append(tag())
			.append(Component.literal(from + " wants to join your squad ").withStyle(ChatFormatting.WHITE))
			.append(button("ACCEPT", "/sfaccept " + from, "Let " + from + " into your squad", ChatFormatting.GREEN)));
	}

	/** First time you load into a world each session: one line saying how to use Squadfall in game. */
	private static boolean hinted;

	public static void tick(Minecraft mc) {
		var p = pendingOpen;
		if (p != null && (!(mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen) || ++pendingTicks > 5)) {
			pendingOpen = null;
			mc.gui.setScreen(p);
		}
		if (hinted || mc.level == null || mc.player == null) return;
		if (mc.player.tickCount < 60) return;
		hinted = true;
		if (dev.squadlobby.client.ui.Notify.chatLines())
			show(Component.empty().append(tag()).append(Component.literal("Squad, friends and messages: ").withStyle(ChatFormatting.GRAY))
				.append(button("OPEN SQUADFALL", "/sfmenu", "Open the Squadfall menu (also in your pause menu)", ChatFormatting.AQUA)));
		dev.squadlobby.client.ui.Notify.toast(dev.squadlobby.client.ui.Notify.Kind.INFO, "Squadfall is with you",
			"Esc > SQUADFALL: squad, ready up, alerts", null, "hint");
	}

	// ---------------------------------------------------------------- commands

	/** Returns true if this was a Squadfall command (so it isn't sent to the server). */
	public static boolean handleCommand(String command) {
		String cmd = command.strip();
		String lower = cmd.toLowerCase(Locale.ROOT);
		String head = lower.split(" ", 2)[0];
		if (!head.startsWith("sf")) return false;
		String rest = cmd.length() > head.length() ? cmd.substring(head.length()).strip() : "";
		switch (head) {
			case "sf", "sfhelp" -> help();
			case "sfmenu", "sfhub" -> open(new dev.squadlobby.client.screen.SquadHubScreen(null));
			case "sfopen" -> {
				if (rest.isEmpty()) { open(new dev.squadlobby.client.screen.InviteScreen(null)); break; }
				open(new dev.squadlobby.client.screen.ConversationScreen(null, rest.split(" ")[0]));
			}
			case "sfc" -> {
				if (rest.isEmpty()) { reply("Usage: /sfc message"); break; }
				if (!PartyClient.state().inSquad()) { reply("You're not in a squad. Use /sfmsg name message to message a friend."); break; }
				PartyClient.chat(rest);
			}
			case "sfmsg", "sfm", "sfdm" -> {
				String[] p = rest.split(" ", 2);
				if (p.length < 2 || p[1].isBlank()) { reply("Usage: /sfmsg name message"); break; }
				PartyClient.dm(p[0], p[1]);
			}
			case "sfinvite", "sfi" -> {
				if (rest.isEmpty()) { reply("Usage: /sfinvite name"); break; }
				PartyClient.invite(rest.split(" ")[0]);
				reply("Invite sent to " + rest.split(" ")[0]);
			}
			case "sfjoin" -> {
				if (rest.isEmpty()) { reply("Usage: /sfjoin CODE"); break; }
				String[] p = rest.split(" ", 2);
				PartyClient.joinCode(p[0]);
				if (p.length > 1 && !p[1].isBlank()) {
					reply("Joining squad " + p[0].toUpperCase(Locale.ROOT) + " and heading to " + p[1].strip() + "...");
					hopTo(p[1].strip());
				} else {
					reply("Joining squad " + p[0].toUpperCase(Locale.ROOT) + "... you'll be together in the lobby when you leave this game.");
				}
			}
			case "sfgo" -> { // jump to the server your squad is playing on
				String target = "";
				PartyClient.State st = PartyClient.state();
				if (st.party() != null) {
					target = PartyClient.serverOf(st.party().leader());
					if (target.isEmpty()) for (PartyClient.Member m : st.others()) { target = PartyClient.serverOf(m.uuid()); if (!target.isEmpty()) break; }
				}
				if (target.isEmpty()) { reply("Nobody in your squad is on a server right now"); break; }
				reply("Heading to " + target + "...");
				hopTo(target);
			}
			case "sfaccept" -> {
				if (rest.isEmpty()) { reply("Usage: /sfaccept name"); break; }
				PartyClient.answerJoinRequest(rest, true);
				reply("Invited " + rest + " into your squad");
			}
			case "sfsquad", "sfs" -> {
				List<String> names = PartyClient.squadNames();
				reply(names.size() <= 1 ? "You're on your own. Invite someone: /sfinvite name" : "Your squad: " + String.join(", ", names));
			}
			case "sfleave" -> { PartyClient.leave(); reply("You left the squad"); }
			default -> { return false; }
		}
		return true;
	}

	/** Opens a Squadfall screen over the game (after the chat screen that ran the command has closed). */
	private static volatile net.minecraft.client.gui.screens.Screen pendingOpen;
	private static int pendingTicks;

	private static void open(net.minecraft.client.gui.screens.Screen screen) {
		pendingOpen = screen;
		pendingTicks = 0;
	}

	private static void reply(String s) {
		show(Component.empty().append(tag()).append(Component.literal(s).withStyle(ChatFormatting.GRAY)));
	}

	private static void help() {
		show(Component.empty().append(tag()).append(button("OPEN SQUADFALL MENU", "/sfmenu", "Squad, chat, friends and settings", ChatFormatting.AQUA))
			.append(" ").append(button("FRIENDS", "/sfopen", "Your friends list", ChatFormatting.GREEN)));
		reply("/sfc message - talk to your squad");
		reply("/sfmsg name message - private message a friend");
		reply("/sfinvite name - invite someone to your squad");
		reply("/sfjoin CODE - join a squad by code");
		reply("/sfgo - go to the server your squad is playing on");
		reply("/sfsquad - who's in your squad   /sfleave - leave it");
	}
}
