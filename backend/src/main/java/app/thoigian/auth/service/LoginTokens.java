package app.thoigian.auth.service;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;

/** Token đăng nhập: cookie giữ token, DB chỉ giữ SHA-256 của nó. */
@Component
public class LoginTokens {
	/** Token và cookie cùng sống 400 ngày (giới hạn tối đa trình duyệt cho phép). */
	public static final Duration LIFETIME = Duration.ofDays(400);
	private final JdbcClient db;
	private final Clock clock;
	private final SecureRandom random = new SecureRandom();

	public LoginTokens(JdbcClient db, Clock clock) {
		this.db = db;
		this.clock = clock;
	}

	public String create() {
		byte[] bytes = new byte[32];
		random.nextBytes(bytes);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		db.sql("insert into login_token (token_hash, created_at) values (?, ?)")
				.params(hash(token), Timestamp.from(clock.instant())).update();
		return token;
	}

	public boolean isValid(String token) {
		// Mốc hết hạn tính theo bean Clock (không dùng now() của SQL) để giờ app và test đồng nhất
		return db.sql("select count(*) from login_token where token_hash = ? and created_at > ?")
				.params(hash(token), Timestamp.from(clock.instant().minus(LIFETIME)))
				.query(Integer.class).single() > 0;
	}

	public void revoke(String token) {
		db.sql("delete from login_token where token_hash = ?").param(hash(token)).update();
	}

	private static String hash(String token) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
