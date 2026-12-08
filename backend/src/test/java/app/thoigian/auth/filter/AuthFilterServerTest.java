package app.thoigian.auth.filter;

import app.thoigian.TestcontainersConfiguration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Chạy trên Tomcat thật và gửi HTTP thô qua socket: đường dẫn đi nguyên văn,
 * không qua client nào tự giải mã hay chuẩn hóa.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"app.username=co",
		"app.scheduling.enabled=false",
		"app.password-hash=$2a$10$8z.aALvBQKVDQ0p2rKSyB.I0GpVBizcfJStMWrtslhpkbDOQQD39C",
})
@Import(TestcontainersConfiguration.class)
class AuthFilterServerTest {
	@LocalServerPort int port;

	@ParameterizedTest
	@ValueSource(strings = {"/api/labels", "/%61pi/labels", "/api/%6cabels", "/api;x/labels", "/api;x=1/today", "/%61pi;x/labels"})
	void getWithoutCookieIs401(String path) throws Exception {
		assertThat(status("GET", path, null)).isEqualTo(401);
	}

	@ParameterizedTest
	@ValueSource(strings = {"/api/settings", "/%61pi/settings", "/api;x/settings", "/api/%73ettings"})
	void putWithoutCookieIs401(String path) throws Exception {
		assertThat(status("PUT", path, "{\"morningTime\":\"09:00\"}")).isEqualTo(401);
	}

	private int status(String method, String rawPath, String body) throws Exception {
		try (Socket s = new Socket("localhost", port)) {
			byte[] bytes = body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8);
			String head = method + " " + rawPath + " HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n"
					+ (body == null ? "" : "Content-Type: application/json\r\nContent-Length: " + bytes.length + "\r\n") + "\r\n";
			OutputStream out = s.getOutputStream();
			out.write(head.getBytes(StandardCharsets.US_ASCII));
			out.write(bytes);
			out.flush();
			String statusLine = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.US_ASCII)).readLine();
			return Integer.parseInt(statusLine.split(" ")[1]);
		}
	}
}
