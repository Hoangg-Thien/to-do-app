package app.thoigian;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest(properties = {
		"app.username=co",
		// BCrypt của "matkhau-dung"
		"app.password-hash=$2a$10$8z.aALvBQKVDQ0p2rKSyB.I0GpVBizcfJStMWrtslhpkbDOQQD39C",
		"app.cookie-secure=true"
})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTest {
	@Autowired protected MockMvc mvc;
	@Autowired protected MutableClock clock;
	@Autowired protected JdbcTemplate jdbc;

	@BeforeEach
	void resetState() {
		clock.setVn("2026-12-08T10:00:00");
		jdbc.execute("truncate task, series, day_note, push_subscription, sent_notification, login_token restart identity cascade");
	}

	protected Cookie loginCookie() throws Exception {
		return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
						.content("{\"username\":\"co\",\"password\":\"matkhau-dung\"}"))
				.andReturn().getResponse().getCookie("sid");
	}
}
