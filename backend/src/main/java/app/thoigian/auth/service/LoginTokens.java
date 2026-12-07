package app.thoigian.auth.service;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.Base64;
import java.util.HexFormat;

/** Token đăng nhập: cookie giữ token, DB chỉ giữ SHA-256 của nó. */
@Component
public class LoginTokens {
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
		return db.sql("select count(*) from login_token where token_hash = ?").param(hash(token))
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
