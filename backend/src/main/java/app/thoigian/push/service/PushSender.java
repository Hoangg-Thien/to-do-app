package app.thoigian.push.service;

import app.thoigian.push.entity.PushSubscription;
import app.thoigian.push.repository.PushSubscriptionRepository;
import app.thoigian.reminder.dto.Notice;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

@Service
public class PushSender {
	private static final Logger log = LoggerFactory.getLogger(PushSender.class);

	private final PushGateway gateway;
	private final PushSubscriptionRepository subs;
	private final JsonMapper json;

	public PushSender(PushGateway gateway, PushSubscriptionRepository subs, JsonMapper json) {
		this.gateway = gateway;
		this.subs = subs;
		this.json = json;
	}

	private record Payload(String title, String body, String url) {}

	/** Gửi tới mọi máy đã bật thông báo, trả số máy gửi thành công. */
	public int sendToAll(Notice n) {
		byte[] payload = payload(n);
		int ok = 0;
		for (PushSubscription s : subs.findAll()) if (send(s, payload)) ok++;
		return ok;
	}

	public boolean sendTo(PushSubscription s, Notice n) {
		return send(s, payload(n));
	}

	/** 2xx là thành công; 404/410 nghĩa là máy đã gỡ đăng ký nên xóa; lỗi khác giữ lại để lần sau thử tiếp. */
	private boolean send(PushSubscription s, byte[] payload) {
		try {
			int status = gateway.send(s, payload);
			if (status >= 200 && status < 300) return true;
			if (status == 404 || status == 410) {
				subs.delete(s);
				log.info("Xóa đăng ký push đã hết hiệu lực ({}): {}", status, s.endpoint());
			} else {
				log.warn("Gửi push lỗi {}: {}", status, s.endpoint());
			}
		} catch (Exception e) {
			log.warn("Gửi push lỗi: {}: {}", s.endpoint(), e.toString());
		}
		return false;
	}

	private byte[] payload(Notice n) {
		return json.writeValueAsBytes(new Payload(n.title(), n.body(), n.url()));
	}
}
