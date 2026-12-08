package app.thoigian.auth.controller;

import app.thoigian.auth.service.LoginThrottle;

import app.thoigian.IntegrationTest;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerTest extends IntegrationTest {

	@Test
	void meWithoutCookieIs401() throws Exception {
		mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
	}

	@Test
	void wrongPasswordIs401() throws Exception {
		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
						.content("{\"username\":\"co\",\"password\":\"sai\"}"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void loginSetsLongLivedHttpOnlyCookie() throws Exception {
		var res = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
						.content("{\"username\":\"co\",\"password\":\"matkhau-dung\"}"))
				.andExpect(status().isNoContent())
				.andReturn().getResponse();
		String setCookie = res.getHeader("Set-Cookie");
		assertThat(setCookie).startsWith("sid=").contains("HttpOnly", "SameSite=Lax", "Max-Age=34560000", "Secure", "Path=/");
	}

	@Test
	void cookieGrantsAccess() throws Exception {
		Cookie sid = loginCookie();
		mvc.perform(get("/api/auth/me").cookie(sid)).andExpect(status().isNoContent());
	}

	@Test
	void bogusCookieIs401() throws Exception {
		mvc.perform(get("/api/auth/me").cookie(new Cookie("sid", "khong-hop-le"))).andExpect(status().isUnauthorized());
	}

	@Test
	void logoutRevokesToken() throws Exception {
		Cookie sid = loginCookie();
		mvc.perform(post("/api/auth/logout").cookie(sid)).andExpect(status().isNoContent());
		mvc.perform(get("/api/auth/me").cookie(sid)).andExpect(status().isUnauthorized());
	}

	@Test
	void lockedAfterFiveFailuresReturns429EvenWithRightPassword() throws Exception {
		throttle.reset("127.0.0.1"); // MockMvc gửi từ 127.0.0.1
		for (int i = 0; i < 5; i++) {
			mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
					.content("{\"username\":\"co\",\"password\":\"sai\"}")).andExpect(status().isUnauthorized());
		}
		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
						.content("{\"username\":\"co\",\"password\":\"matkhau-dung\"}"))
				.andExpect(status().isTooManyRequests());
		throttle.reset("127.0.0.1"); // MockMvc gửi từ 127.0.0.1
	}

	@org.springframework.beans.factory.annotation.Autowired LoginThrottle throttle;

	@Test
	void tokenStoredOnlyAsHash() throws Exception {
		Cookie sid = loginCookie();
		String stored = jdbc.queryForObject("select token_hash from login_token", String.class);
		assertThat(stored).isNotEqualTo(sid.getValue()).hasSize(64);
	}

	@Test
	void tokenExpiresAfter400DaysByAppClock() throws Exception {
		Cookie sid = loginCookie();
		clock.advanceMinutes(400L * 24 * 60 - 1);
		mvc.perform(get("/api/auth/me").cookie(sid)).andExpect(status().isNoContent());
		clock.advanceMinutes(1);
		mvc.perform(get("/api/auth/me").cookie(sid)).andExpect(status().isUnauthorized());
	}
}
