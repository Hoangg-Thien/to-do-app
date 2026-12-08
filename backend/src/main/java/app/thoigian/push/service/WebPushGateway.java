package app.thoigian.push.service;

import app.thoigian.push.entity.PushSubscription;
import nl.martijndwars.webpush.Encoding;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import nl.martijndwars.webpush.Urgency;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.security.GeneralSecurityException;
import java.security.Security;

/** Gửi thật qua Web Push (VAPID, mã hóa aes128gcm, Safari/iOS chỉ nhận kiểu này). */
@Component
public class WebPushGateway implements PushGateway {
	/** Nhắc trễ quá 15 phút thì không còn ý nghĩa (khớp cửa sổ 15 phút của job nhắc). */
	static final int TTL_SECONDS = 15 * 60;

	static {
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) Security.addProvider(new BouncyCastleProvider());
	}

	private final String publicKey, privateKey, subject;
	private PushService service;

	public WebPushGateway(@Value("${app.vapid.public-key}") String publicKey,
						  @Value("${app.vapid.private-key}") String privateKey,
						  @Value("${app.vapid.subject}") String subject) {
		this.publicKey = publicKey;
		this.privateKey = privateKey;
		this.subject = subject;
	}

	@Override
	public int send(PushSubscription s, byte[] payload) throws Exception {
		Notification n = Notification.builder().endpoint(s.endpoint()).userPublicKey(s.p256dh()).userAuth(s.auth())
				.payload(payload).ttl(TTL_SECONDS).urgency(Urgency.HIGH).build();
		return service().send(n, Encoding.AES128GCM).getStatusLine().getStatusCode();
	}

	// Tạo khi gửi lần đầu, để app vẫn chạy được (chỉ không gửi được) khi chưa cấu hình VAPID
	private synchronized PushService service() throws GeneralSecurityException {
		if (service == null) {
			if (publicKey.isBlank() || privateKey.isBlank()) throw new IllegalStateException("Chưa cấu hình VAPID_PUBLIC_KEY / VAPID_PRIVATE_KEY");
			service = new PushService(publicKey, privateKey, subject);
		}
		return service;
	}
}
