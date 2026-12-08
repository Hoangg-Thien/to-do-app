package app.thoigian;

import app.thoigian.push.entity.PushSubscription;
import app.thoigian.push.service.PushGateway;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Gateway giả cho test: ghi lại những gì được gửi, trả mã HTTP theo endpoint (mặc định 201). */
public class FakePushGateway implements PushGateway {
	public record Sent(String endpoint, String payload) {}

	public final List<Sent> sent = new ArrayList<>();
	public final Map<String, Integer> statusByEndpoint = new HashMap<>();
	public final Map<String, RuntimeException> errorByEndpoint = new HashMap<>();

	public void reset() {
		sent.clear();
		statusByEndpoint.clear();
		errorByEndpoint.clear();
	}

	@Override
	public synchronized int send(PushSubscription s, byte[] payload) {
		RuntimeException e = errorByEndpoint.get(s.endpoint());
		if (e != null) throw e;
		sent.add(new Sent(s.endpoint(), new String(payload, StandardCharsets.UTF_8)));
		return statusByEndpoint.getOrDefault(s.endpoint(), 201);
	}
}
