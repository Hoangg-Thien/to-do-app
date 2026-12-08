package app.thoigian.push.controller;

import app.thoigian.IntegrationTest;
import app.thoigian.push.entity.PushSubscription;
import app.thoigian.push.repository.PushSubscriptionRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PushControllerTest extends IntegrationTest {
	@Autowired PushSubscriptionRepository subs;
	Cookie sid;

	@BeforeEach
	void login() throws Exception { sid = loginCookie(); }

	static String body(String endpoint, String p256dh) {
		return "{\"endpoint\":\"" + endpoint + "\",\"keys\":{\"p256dh\":\"" + p256dh + "\",\"auth\":\"auth-1\"}}";
	}

	@Test
	void subscribeUpsertsAndSendsConfirmation() throws Exception {
		String ep = "https://web.push.apple.com/abc";
		mvc.perform(post("/api/push/subscribe").cookie(sid).contentType(MediaType.APPLICATION_JSON).content(body(ep, "key-1")))
				.andExpect(status().isNoContent());
		mvc.perform(post("/api/push/subscribe").cookie(sid).contentType(MediaType.APPLICATION_JSON).content(body(ep, "key-2")))
				.andExpect(status().isNoContent());
		assertThat(subs.findAll()).singleElement().satisfies(s -> {
			assertThat(s.endpoint()).isEqualTo(ep);
			assertThat(s.p256dh()).isEqualTo("key-2");
		});
		assertThat(push.sent).hasSize(2).allSatisfy(s -> {
			assertThat(s.endpoint()).isEqualTo(ep);
			assertThat(s.payload()).contains("\"title\":\"Đã bật thông báo\"");
		});
	}

	@Test
	void confirmationGoesOnlyToNewDevice() throws Exception {
		subs.save(new PushSubscription("https://web.push.apple.com/old", "p", "a"));
		mvc.perform(post("/api/push/subscribe").cookie(sid).contentType(MediaType.APPLICATION_JSON)
				.content(body("https://web.push.apple.com/new", "k"))).andExpect(status().isNoContent());
		assertThat(push.sent).extracting(s -> s.endpoint()).containsExactly("https://web.push.apple.com/new");
	}

	@Test
	void publicKeyWithoutLogin() throws Exception {
		mvc.perform(get("/api/push/public-key")).andExpect(status().isOk())
				.andExpect(jsonPath("$.publicKey").value("BTest-public-key"));
	}

	@Test
	void subscribeRequiresLogin() throws Exception {
		mvc.perform(post("/api/push/subscribe").contentType(MediaType.APPLICATION_JSON).content(body("https://x.test/a", "k")))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void badSubscriptionIs400() throws Exception {
		for (String bad : new String[]{
				body("http://web.push.apple.com/abc", "k"), // không phải https
				body("https://web.push.apple.com/abc", ""),
				"{\"endpoint\":\"https://web.push.apple.com/abc\"}",
		}) {
			mvc.perform(post("/api/push/subscribe").cookie(sid).contentType(MediaType.APPLICATION_JSON).content(bad))
					.andExpect(status().isBadRequest());
		}
		assertThat(subs.count()).isZero();
	}
}
