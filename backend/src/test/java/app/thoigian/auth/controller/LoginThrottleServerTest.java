package app.thoigian.auth.controller;

import app.thoigian.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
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
 * Sau Caddy, mọi request tới app đều từ IP của Caddy (ở đây 127.0.0.1); IP thật nằm trong X-Forwarded-For.
 * Chạy trên Tomcat thật để kiểm cấu hình server.forward-headers-strategy.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"app.username=co",
		"app.scheduling.enabled=false",
		"app.password-hash=$2a$10$8z.aALvBQKVDQ0p2rKSyB.I0GpVBizcfJStMWrtslhpkbDOQQD39C",
})
@Import(TestcontainersConfiguration.class)
class LoginThrottleServerTest {
	@LocalServerPort int port;

	@Test
	void lockIsPerClientIpBehindProxy() throws Exception {
		String attacker = "203.0.113.5", owner = "198.51.100.7";
		for (int i = 0; i < 5; i++) assertThat(login(attacker, "sai")).isEqualTo(401);
		assertThat(login(attacker, "matkhau-dung")).isEqualTo(429);
		assertThat(login(owner, "matkhau-dung")).isEqualTo(204);
	}

	private int login(String clientIp, String password) throws Exception {
		byte[] body = ("{\"username\":\"co\",\"password\":\"" + password + "\"}").getBytes(StandardCharsets.UTF_8);
		try (Socket s = new Socket("localhost", port)) {
			String head = "POST /api/auth/login HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n"
					+ "X-Forwarded-For: " + clientIp + "\r\nX-Forwarded-Proto: https\r\n"
					+ "Content-Type: application/json\r\nContent-Length: " + body.length + "\r\n\r\n";
			OutputStream out = s.getOutputStream();
			out.write(head.getBytes(StandardCharsets.US_ASCII));
			out.write(body);
			out.flush();
			String statusLine = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.US_ASCII)).readLine();
			return Integer.parseInt(statusLine.split(" ")[1]);
		}
	}
}
