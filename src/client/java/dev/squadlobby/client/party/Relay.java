package dev.squadlobby.client.party;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * A tiny MQTT 3.1.1 client over secure WebSocket (port 443-style wss) to ONE free public message relay.
 * No server for players to run and no ports to open: works on almost any network, Windows or Mac.
 * {@link Relays} keeps two of these connected at once, so squads still work when one relay is down
 * or blocked on someone's network.
 */
public final class Relay {
	/** Public relays. */
	static final List<String> BROKERS = List.of(
		"wss://broker.emqx.io:8084/mqtt",
		"wss://broker.hivemq.com:8884/mqtt",
		"wss://test.mosquitto.org:8081/mqtt"
	);

	/** A message from the relay. retained = an old stored message delivered because we just subscribed. */
	public interface Handler { void onMessage(String topic, byte[] payload, boolean retained); }

	/** If nothing at all arrives for this long (not even a ping reply), the connection is dead: reconnect. */
	private static final long SILENT_MS = 25_000;

	/** Nothing Squadfall sends is near this big. Bigger messages are skipped without being stored, so nobody can fill your memory. */
	private static final int MAX_PACKET = 256 * 1024;

	private final String url;
	private final Handler onMessage;
	private final Runnable onConnected;
	private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
	private final Map<String, Boolean> subscriptions = new ConcurrentHashMap<>();
	private volatile WebSocket ws;
	private volatile boolean connected;
	private volatile long lastHeard;
	public volatile String lastError = "";
	private int packetId = 1;
	private final ByteArrayOutputStream incoming = new ByteArrayOutputStream();

	public Relay(String url, Handler onMessage, Runnable onConnected) {
		this.url = url;
		this.onMessage = onMessage;
		this.onConnected = onConnected;
	}

	/** Connected, and the relay is still answering. */
	public boolean connected() {
		if (connected && System.currentTimeMillis() - lastHeard > SILENT_MS) { // half-open socket: drop it
			lastError = url + ": went silent";
			close();
		}
		return connected;
	}

	public String broker() { return url; }

	/** Connects to this relay. Blocking; call from a background thread. */
	public synchronized boolean connect() {
		if (connected) return true;
		try {
			CompletableFuture<Boolean> ack = new CompletableFuture<>();
			pendingConnack = ack;
			synchronized (recvLock) { incoming.reset(); skipBytes = 0; }
			ws = http.newWebSocketBuilder()
				.subprotocols("mqtt")
				.connectTimeout(Duration.ofSeconds(8))
				.buildAsync(URI.create(url), new Listener())
				.get(10, TimeUnit.SECONDS);
			send(connectPacket("sqf-" + UUID.randomUUID().toString().substring(0, 18)));
			if (ack.get(8, TimeUnit.SECONDS)) {
				connected = true;
				lastHeard = System.currentTimeMillis();
				for (String topic : subscriptions.keySet()) send(subscribePacket(topic));
				onConnected.run();
				return true;
			}
		} catch (Exception e) {
			lastError = url + ": " + e;
			closeQuietly();
		}
		return false;
	}

	public void subscribe(String topic) {
		if (subscriptions.put(topic, Boolean.TRUE) == null && connected) send(subscribePacket(topic));
	}

	public void unsubscribe(String topic) {
		if (subscriptions.remove(topic) != null && connected) send(unsubscribePacket(topic));
	}

	public void publish(String topic, byte[] payload, boolean retain) {
		if (connected) send(publishPacket(topic, payload, retain));
	}

	public void ping() {
		if (connected) send(new byte[]{(byte) 0xC0, 0});
	}

	public void close() {
		connected = false;
		closeQuietly();
	}

	private void closeQuietly() {
		WebSocket w = ws;
		ws = null;
		if (w != null) try { w.abort(); } catch (Exception ignored) {}
	}

	private final Object sendLock = new Object();
	private final Object recvLock = new Object();

	private void send(byte[] packet) {
		WebSocket w = ws;
		if (w == null) return;
		synchronized (sendLock) {
			try {
				w.sendBinary(ByteBuffer.wrap(packet), true).get(8, TimeUnit.SECONDS);
			} catch (Exception e) {
				connected = false;
				closeQuietly();
			}
		}
	}

	// ------------------------------------------------------------------ packets

	private static byte[] connectPacket(String clientId) {
		ByteArrayOutputStream body = new ByteArrayOutputStream();
		writeString(body, "MQTT");
		body.write(4);            // protocol level 3.1.1
		body.write(0x02);         // clean session
		body.write(0); body.write(60); // keep-alive 60s
		writeString(body, clientId);
		return packet(0x10, body.toByteArray());
	}

	private byte[] subscribePacket(String topic) {
		ByteArrayOutputStream body = new ByteArrayOutputStream();
		int id = nextId();
		body.write(id >> 8); body.write(id & 0xFF);
		writeString(body, topic);
		body.write(0); // QoS 0
		return packet(0x82, body.toByteArray());
	}

	private byte[] unsubscribePacket(String topic) {
		ByteArrayOutputStream body = new ByteArrayOutputStream();
		int id = nextId();
		body.write(id >> 8); body.write(id & 0xFF);
		writeString(body, topic);
		return packet(0xA2, body.toByteArray());
	}

	private static byte[] publishPacket(String topic, byte[] payload, boolean retain) {
		ByteArrayOutputStream body = new ByteArrayOutputStream();
		writeString(body, topic);
		body.writeBytes(payload);
		return packet(0x30 | (retain ? 1 : 0), body.toByteArray());
	}

	private int nextId() {
		synchronized (sendLock) {
			packetId = packetId % 65000 + 1;
			return packetId;
		}
	}

	private static byte[] packet(int header, byte[] body) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.write(header);
		int len = body.length;
		do {
			int b = len % 128;
			len /= 128;
			if (len > 0) b |= 0x80;
			out.write(b);
		} while (len > 0);
		out.writeBytes(body);
		return out.toByteArray();
	}

	private static void writeString(ByteArrayOutputStream out, String s) {
		byte[] b = s.getBytes(StandardCharsets.UTF_8);
		out.write(b.length >> 8); out.write(b.length & 0xFF);
		out.writeBytes(b);
	}

	// ------------------------------------------------------------------ receiving

	private volatile CompletableFuture<Boolean> pendingConnack;

	private void feed(ByteBuffer data) {
		synchronized (recvLock) { feedLocked(data); }
	}

	/** Bytes left of an oversized packet that is being thrown away. */
	private int skipBytes;

	private void feedLocked(ByteBuffer data) {
		lastHeard = System.currentTimeMillis();
		byte[] chunk = new byte[data.remaining()];
		data.get(chunk);
		int from = Math.min(skipBytes, chunk.length);
		skipBytes -= from;
		incoming.write(chunk, from, chunk.length - from);
		byte[] buf = incoming.toByteArray();
		int pos = 0;
		while (true) {
			if (buf.length - pos < 2) break;
			int header = buf[pos] & 0xFF;
			int mult = 1, len = 0, i = pos + 1;
			boolean complete = false;
			while (i < buf.length && i - pos <= 4) { // (a length is at most 4 bytes)
				int b = buf[i++] & 0xFF;
				len += (b & 0x7F) * mult;
				mult *= 128;
				if ((b & 0x80) == 0) { complete = true; break; }
			}
			if (!complete && i - pos > 4) throw new IllegalStateException("bad packet length"); // the socket is closed and reconnects
			if (complete && len > MAX_PACKET) {
				int have = Math.min(len, buf.length - i);
				skipBytes = len - have;
				pos = i + have;
				continue;
			}
			if (!complete || buf.length - i < len) break;
			handlePacket(header, buf, i, len);
			pos = i + len;
		}
		incoming.reset();
		incoming.write(buf, pos, buf.length - pos);
	}

	private void handlePacket(int header, byte[] buf, int start, int len) {
		int type = header >> 4;
		if (type == 2) { // CONNACK
			CompletableFuture<Boolean> ack = pendingConnack;
			if (ack != null) ack.complete(len >= 2 && buf[start + 1] == 0);
		} else if (type == 3) { // PUBLISH
			int qos = (header >> 1) & 3;
			boolean retained = (header & 1) != 0;
			if (len < 2) return;
			int tl = ((buf[start] & 0xFF) << 8) | (buf[start + 1] & 0xFF);
			String topic = new String(buf, start + 2, tl, StandardCharsets.UTF_8);
			int p = start + 2 + tl + (qos > 0 ? 2 : 0);
			if (p > start + len) return;
			byte[] payload = new byte[start + len - p];
			System.arraycopy(buf, p, payload, 0, payload.length);
			try { onMessage.onMessage(topic, payload, retained); } catch (RuntimeException ignored) {}
		}
	}

	private final class Listener implements WebSocket.Listener {
		@Override
		public CompletionStage<?> onBinary(WebSocket webSocket, ByteBuffer data, boolean last) {
			feed(data);
			webSocket.request(1);
			return null;
		}

		@Override
		public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
			connected = false;
			return null;
		}

		@Override
		public void onError(WebSocket webSocket, Throwable error) {
			connected = false;
		}
	}
}
