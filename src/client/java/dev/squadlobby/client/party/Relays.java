package dev.squadlobby.client.party;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Two public relays at once. Everything is sent through both and received from both (duplicates are
 * dropped), so if one relay is down, slow or blocked on a friend's network, the squad still sees each other.
 * If one fails, the third relay stands in.
 */
public final class Relays {
	private static final int WANTED = 2;
	private static final long RETRY_MS = 10_000;

	private final List<Relay> relays = new ArrayList<>();
	private final long[] lastTry;
	private final Relay.Handler delegate;
	public volatile String lastError = "";

	/** onConnected runs each time one of the relays (re)connects. */
	public Relays(Relay.Handler onMessage, Runnable onConnected) {
		this.delegate = onMessage;
		for (String url : Relay.BROKERS) relays.add(new Relay(url, this::deliver, onConnected));
		lastTry = new long[relays.size()];
	}

	/** Connected to at least one relay. */
	public boolean connected() {
		for (Relay r : relays) if (r.connected()) return true;
		return false;
	}

	public int connectedCount() {
		int n = 0;
		for (Relay r : relays) if (r.connected()) n++;
		return n;
	}

	public String broker() {
		StringBuilder sb = new StringBuilder();
		for (Relay r : relays) if (r.connected()) { if (!sb.isEmpty()) sb.append(" + "); sb.append(r.broker()); }
		return sb.toString();
	}

	private final java.util.concurrent.ExecutorService connector = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "Squadfall-Relay");
		t.setDaemon(true);
		return t;
	});
	private volatile boolean connecting;

	/**
	 * Keeps two relays connected: tries the missing ones (in order, every 10 seconds each) on a background thread,
	 * so a slow relay never holds up the squad. Returns true if at least one is connected right now.
	 */
	public boolean maintain() {
		if (!connecting && connectedCount() < WANTED) {
			connecting = true;
			connector.execute(() -> {
				try { connectMissing(); } finally { connecting = false; }
			});
		}
		return connected();
	}

	private void connectMissing() {
		long now = System.currentTimeMillis();
		int have = connectedCount();
		for (int i = 0; i < relays.size() && have < WANTED; i++) {
			Relay r = relays.get(i);
			if (r.connected() || now - lastTry[i] < RETRY_MS) continue;
			lastTry[i] = now;
			if (r.connect()) have++;
			else lastError = r.lastError;
		}
	}

	/** Leaving the game: say goodbye on every relay right away (no waiting on slow ones). */
	public void publishNow(String topic, byte[] payload, boolean retain) {
		publish(topic, payload, retain);
	}

	public void subscribe(String topic) { for (Relay r : relays) r.subscribe(topic); }
	public void unsubscribe(String topic) { for (Relay r : relays) r.unsubscribe(topic); }
	public void publish(String topic, byte[] payload, boolean retain) { for (Relay r : relays) r.publish(topic, payload, retain); }
	public void ping() { for (Relay r : relays) r.ping(); }

	// ---- the same message arrives once per relay: pass it on once ----

	private final Map<String, Long> seen = new LinkedHashMap<>();

	private void deliver(String topic, byte[] payload, boolean retained) {
		String key = topic + "#" + payload.length + "#" + java.util.Arrays.hashCode(payload);
		long now = System.currentTimeMillis();
		synchronized (seen) {
			Long at = seen.get(key);
			// encrypted messages are never byte-for-byte the same twice; an empty "clear" can repeat, so it expires fast
			long window = payload.length == 0 ? 3_000 : 60_000;
			if (at != null && now - at < window) return;
			seen.put(key, now);
			if (seen.size() > 4000) {
				var it = seen.entrySet().iterator();
				while (it.hasNext() && seen.size() > 3000) { it.next(); it.remove(); }
			}
		}
		delegate.onMessage(topic, payload, retained);
	}
}
