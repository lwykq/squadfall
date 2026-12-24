package dev.squadlobby.client.compat;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** This Minecraft version has no friends list of its own, so everyone comes from Squadfall's list (see party.Friends). */
public final class NoMinecraftFriends {
	public static final NoMinecraftFriends INSTANCE = new NoMinecraftFriends();

	private NoMinecraftFriends() {}

	public record PlayerData(UUID id, String name) {}

	public List<PlayerData> getFriends() { return List.of(); }
	public List<PlayerData> getIncomingRequests() { return List.of(); }

	public boolean isFriend(UUID id) {
		for (String f : dev.squadlobby.client.party.Friends.all()) if (id != null && id.equals(dev.squadlobby.client.party.PartyClient.uuidOf(f))) return true;
		return false;
	}

	/** Adding someone puts them on Squadfall's list (LobbyScreen does that right after this). */
	public CompletableFuture<Void> sendFriendRequest(String name) { return CompletableFuture.completedFuture(null); }
	public CompletableFuture<Void> acceptIncomingFriendRequest(UUID id) { return CompletableFuture.completedFuture(null); }
	public CompletableFuture<Void> declineIncomingFriendRequest(UUID id) { return CompletableFuture.completedFuture(null); }
}
