package app.thoigian.settings.controller;

import app.thoigian.IntegrationTest;
import app.thoigian.settings.repository.AppSettingsRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SettingsControllerTest extends IntegrationTest {
	@Autowired AppSettingsRepository settings;
	Cookie sid;

	@BeforeEach
	void login() throws Exception { sid = loginCookie(); }

	@Test
	void defaultMorningTimeIs0630() throws Exception {
		mvc.perform(get("/api/settings").cookie(sid)).andExpect(status().isOk())
				.andExpect(jsonPath("$.morningTime").value("06:30"));
	}

	@Test
	void putThenGet() throws Exception {
		mvc.perform(put("/api/settings").cookie(sid).contentType(MediaType.APPLICATION_JSON).content("{\"morningTime\":\"07:15\"}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.morningTime").value("07:15"));
		mvc.perform(get("/api/settings").cookie(sid)).andExpect(jsonPath("$.morningTime").value("07:15"));
		assertThat(settings.get().morningTime()).isEqualTo(LocalTime.of(7, 15));
	}

	@Test
	void badTimeIs400() throws Exception {
		for (String bad : new String[]{"\"7h15\"", "\"25:00\"", "null", "\"\""}) {
			mvc.perform(put("/api/settings").cookie(sid).contentType(MediaType.APPLICATION_JSON).content("{\"morningTime\":" + bad + "}"))
					.andExpect(status().isBadRequest());
		}
		mvc.perform(get("/api/settings").cookie(sid)).andExpect(jsonPath("$.morningTime").value("06:30"));
	}

	@Test
	void requiresLogin() throws Exception {
		mvc.perform(get("/api/settings")).andExpect(status().isUnauthorized());
	}
}
