package app.thoigian.push.service;

import app.thoigian.IntegrationTest;
import app.thoigian.push.entity.PushSubscription;
import app.thoigian.push.repository.PushSubscriptionRepository;
import app.thoigian.reminder.dto.Notice;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

class PushSenderTest extends IntegrationTest {
	static final String A = "https://web.push.apple.com/a", B = "https://web.push.apple.com/b";
	@Autowired PushSender sender;
	@Autowired PushSubscriptionRepository subs;

	final Notice notice = new Notice("task:1:2026-12-08:17:30:30", "17:30 Dạy thêm", "Còn 30 phút nữa", "/");

	@Test
	void gone410RemovesSubscriptionOthersStillSent() {
		subs.save(new PushSubscription(A, "p256dh-a", "auth-a"));
		subs.save(new PushSubscription(B, "p256dh-b", "auth-b"));
		push.statusByEndpoint.put(A, 410);
		assertThat(sender.sendToAll(notice)).isEqualTo(1);
		assertThat(subs.findAll()).extracting(PushSubscription::endpoint).containsExactly(B);
	}

	@Test
	void notFound404AlsoRemoves() {
		subs.save(new PushSubscription(A, "p", "a"));
		push.statusByEndpoint.put(A, 404);
		assertThat(sender.sendToAll(notice)).isZero();
		assertThat(subs.count()).isZero();
	}

	@Test
	void otherErrorKeepsSubscription() {
		subs.save(new PushSubscription(A, "p", "a"));
		subs.save(new PushSubscription(B, "p", "a"));
		push.statusByEndpoint.put(A, 500);
		push.errorByEndpoint.put(B, new IllegalStateException("mất mạng"));
		assertThat(sender.sendToAll(notice)).isZero();
		assertThat(subs.count()).isEqualTo(2);
	}

	@Test
	void payloadIsJsonTitleBodyUrl() {
		subs.save(new PushSubscription(A, "p", "a"));
		sender.sendToAll(notice);
		assertThat(push.sent).singleElement().satisfies(s ->
				assertThat(s.payload()).isEqualTo("{\"title\":\"17:30 Dạy thêm\",\"body\":\"Còn 30 phút nữa\",\"url\":\"/\"}"));
	}
}
