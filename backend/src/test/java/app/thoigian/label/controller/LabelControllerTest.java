package app.thoigian.label.controller;

import app.thoigian.IntegrationTest;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LabelControllerTest extends IntegrationTest {
	Cookie sid;

	@BeforeEach
	void login() throws Exception { sid = loginCookie(); }

	@Test
	void seededLabels() throws Exception {
		mvc.perform(get("/api/labels").cookie(sid))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[*].name", contains("Trường", "Dạy thêm", "Tiệm sách")))
				.andExpect(jsonPath("$[0].color").value("#2563EB"))
				.andExpect(jsonPath("$[0].sortOrder").doesNotExist());
	}

	@Test
	void createRenameRecolorDelete() throws Exception {
		mvc.perform(post("/api/labels").cookie(sid).contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"Gia đình\",\"color\":\"#DB2777\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(4))
				.andExpect(jsonPath("$.name").value("Gia đình"));
		mvc.perform(get("/api/labels").cookie(sid)).andExpect(jsonPath("$[3].name").value("Gia đình"));

		mvc.perform(patch("/api/labels/4").cookie(sid).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Nhà\"}"))
				.andExpect(jsonPath("$.name").value("Nhà")).andExpect(jsonPath("$.color").value("#DB2777"));
		mvc.perform(patch("/api/labels/4").cookie(sid).contentType(MediaType.APPLICATION_JSON).content("{\"color\":\"#7C3AED\"}"))
				.andExpect(jsonPath("$.name").value("Nhà")).andExpect(jsonPath("$.color").value("#7C3AED"));

		mvc.perform(delete("/api/labels/4").cookie(sid)).andExpect(status().isNoContent());
		mvc.perform(get("/api/labels").cookie(sid)).andExpect(jsonPath("$", hasSize(3)));
	}

	@Test
	void presetLabelCanBeRenamed() throws Exception {
		mvc.perform(patch("/api/labels/1").cookie(sid).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Trường TH\"}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Trường TH"));
	}

	@Test
	void rejectsBadColor() throws Exception {
		mvc.perform(post("/api/labels").cookie(sid).contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"X\",\"color\":\"đỏ\"}")).andExpect(status().isBadRequest());
		mvc.perform(patch("/api/labels/1").cookie(sid).contentType(MediaType.APPLICATION_JSON)
				.content("{\"color\":\"#12345\"}")).andExpect(status().isBadRequest());
	}

	@Test
	void rejectsBlankName() throws Exception {
		mvc.perform(post("/api/labels").cookie(sid).contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"  \",\"color\":\"#DB2777\"}")).andExpect(status().isBadRequest());
	}

	@Test
	void unknownLabelIs404() throws Exception {
		mvc.perform(patch("/api/labels/99").cookie(sid).contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"X\"}")).andExpect(status().isNotFound());
	}

	@Test
	void deleteLabelClearsTasks() throws Exception {
		jdbc.update("insert into task (title, date, label_id) values ('Soạn giáo án', '2026-12-08', 1)");
		mvc.perform(delete("/api/labels/1").cookie(sid)).andExpect(status().isNoContent());
		Long labelId = jdbc.queryForObject("select label_id from task where title = 'Soạn giáo án'", Long.class);
		assertThat(labelId).isNull();
	}
}
