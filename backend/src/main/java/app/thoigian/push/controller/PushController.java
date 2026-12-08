package app.thoigian.push.controller;

import app.thoigian.push.entity.PushSubscription;
import app.thoigian.push.repository.PushSubscriptionRepository;
import app.thoigian.push.service.PushSender;
import app.thoigian.reminder.dto.Notice;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/push")
public class PushController {
	static final Notice CONFIRMATION = new Notice("confirm", "Đã bật thông báo",
			"Bạn sẽ nhận nhắc việc và tóm tắt buổi sáng trên máy này.", "/");

	private final PushSubscriptionRepository subs;
	private final PushSender sender;
	private final String publicKey;

	public PushController(PushSubscriptionRepository subs, PushSender sender, @Value("${app.vapid.public-key}") String publicKey) {
		this.subs = subs;
		this.sender = sender;
		this.publicKey = publicKey;
	}

	record PublicKey(String publicKey) {}
	record Keys(String p256dh, String auth) {}
	/** Đúng dạng PushSubscription.toJSON() của trình duyệt. */
	record SubscribeInput(String endpoint, Keys keys) {}

	/** Không cần đăng nhập (AuthFilter để ngỏ đường này). */
	@GetMapping("/public-key")
	PublicKey publicKey() {
		if (publicKey.isBlank()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Máy chủ chưa cấu hình thông báo");
		return new PublicKey(publicKey);
	}

	@PostMapping("/subscribe")
	ResponseEntity<Void> subscribe(@RequestBody SubscribeInput in) {
		PushSubscription s = save(in);
		sender.sendTo(s, CONFIRMATION);
		return ResponseEntity.noContent().build();
	}

	PushSubscription save(SubscribeInput in) {
		// Server sẽ POST tới endpoint này: chỉ nhận https để không bị dùng gọi vào địa chỉ nội bộ qua http
		if (in.endpoint() == null || !in.endpoint().startsWith("https://") || in.keys() == null
				|| blank(in.keys().p256dh()) || blank(in.keys().auth())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Đăng ký thông báo không hợp lệ");
		}
		PushSubscription s = subs.findById(in.endpoint()).orElse(null);
		if (s == null) s = new PushSubscription(in.endpoint(), in.keys().p256dh(), in.keys().auth());
		else s.setKeys(in.keys().p256dh(), in.keys().auth());
		return subs.save(s);
	}

	private static boolean blank(String v) { return v == null || v.isBlank(); }
}
