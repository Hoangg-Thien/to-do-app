package app.thoigian.auth.controller;

import app.thoigian.auth.service.LoginThrottle;
import app.thoigian.auth.service.LoginTokens;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
	public static final String COOKIE = "sid";
	private static final BCryptPasswordEncoder BCRYPT = new BCryptPasswordEncoder();

	private final LoginTokens tokens;
	private final LoginThrottle throttle;
	private final String username;
	private final String passwordHash;
	private final boolean cookieSecure;

	public AuthController(LoginTokens tokens, LoginThrottle throttle,
						  @Value("${app.username}") String username,
						  @Value("${app.password-hash}") String passwordHash,
						  @Value("${app.cookie-secure}") boolean cookieSecure) {
		this.tokens = tokens;
		this.throttle = throttle;
		this.username = username;
		this.passwordHash = passwordHash;
		this.cookieSecure = cookieSecure;
	}

	record LoginRequest(String username, String password) {}

	@PostMapping("/login")
	ResponseEntity<Void> login(@RequestBody LoginRequest req, HttpServletRequest http) {
		String ip = http.getRemoteAddr(); // IP thật của người dùng, kể cả sau Caddy (server.forward-headers-strategy)
		if (throttle.isLocked(ip)) return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
		boolean ok = !username.isEmpty() && !passwordHash.isEmpty()
				&& username.equals(req.username())
				&& req.password() != null && BCRYPT.matches(req.password(), passwordHash);
		if (!ok) {
			throttle.recordFailure(ip);
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
		}
		throttle.reset(ip);
		return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie(tokens.create(), LoginTokens.LIFETIME)).build();
	}

	@PostMapping("/logout")
	ResponseEntity<Void> logout(@CookieValue(COOKIE) String token) {
		tokens.revoke(token);
		return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO)).build();
	}

	/** Đến được đây nghĩa là AuthFilter đã cho qua. */
	@GetMapping("/me")
	ResponseEntity<Void> me() {
		return ResponseEntity.noContent().build();
	}

	private String cookie(String value, Duration maxAge) {
		return ResponseCookie.from(COOKIE, value).httpOnly(true).secure(cookieSecure)
				.sameSite("Lax").path("/").maxAge(maxAge).build().toString();
	}
}
