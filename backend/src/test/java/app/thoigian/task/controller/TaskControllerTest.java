package app.thoigian.task.controller;

import app.thoigian.IntegrationTest;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TaskControllerTest extends IntegrationTest {
	Cookie sid;

	@BeforeEach
	void login() throws Exception { sid = loginCookie(); }

	ResultActions send(MockHttpServletRequestBuilder req, String json) throws Exception {
		return mvc.perform(req.cookie(sid).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	long create(String json) throws Exception {
		String body = send(post("/api/tasks"), json).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return Long.parseLong(body.replaceAll(".*\"taskId\":(\\d+).*", "$1"));
	}

	@Test
	void titleOnlyDefaultsToToday() throws Exception {
		clock.setVn("2026-12-08T10:00:00");
		send(post("/api/tasks"), "{\"title\":\"Soạn giáo án\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.taskId").isNumber())
				.andExpect(jsonPath("$.title").value("Soạn giáo án"))
				.andExpect(jsonPath("$.date").value("2026-12-08"))
				.andExpect(jsonPath("$.startTime").isEmpty())
				.andExpect(jsonPath("$.remindMinutes").isEmpty())
				.andExpect(jsonPath("$.isDeadline").value(false))
				.andExpect(jsonPath("$.seriesId").isEmpty())
				.andExpect(jsonPath("$.occurrenceDate").isEmpty())
				.andExpect(jsonPath("$.repeatWeekdays").isEmpty())
				.andExpect(jsonPath("$.done").value(false));
	}

	@Test
	void todayIsVietnamDateWhenUtcIsStillYesterday() throws Exception {
		clock.set(java.time.Instant.parse("2026-12-07T23:30:00Z"));
		send(post("/api/tasks"), "{\"title\":\"Sớm\"}").andExpect(jsonPath("$.date").value("2026-12-08"));
	}

	@Test
	void timedTaskDefaultsTo30MinReminder() throws Exception {
		send(post("/api/tasks"), "{\"title\":\"Dạy thêm\",\"startTime\":\"17:30\",\"endTime\":\"19:00\"}")
				.andExpect(jsonPath("$.startTime").value("17:30"))
				.andExpect(jsonPath("$.endTime").value("19:00"))
				.andExpect(jsonPath("$.remindMinutes").value(30));
		send(post("/api/tasks"), "{\"title\":\"Không nhắc\",\"startTime\":\"17:30\",\"remindMinutes\":null}")
				.andExpect(jsonPath("$.remindMinutes").isEmpty());
		send(post("/api/tasks"), "{\"title\":\"Nhắc 1 tiếng\",\"startTime\":\"17:30\",\"remindMinutes\":60}")
				.andExpect(jsonPath("$.remindMinutes").value(60));
	}

	@Test
	void allOptionalFieldsSaved() throws Exception {
		send(post("/api/tasks"), "{\"title\":\"Bài hội khoa\",\"date\":\"2026-12-11\",\"labelId\":1,\"isDeadline\":true,\"note\":\"Nộp cho tổ trưởng\"}")
				.andExpect(jsonPath("$.date").value("2026-12-11"))
				.andExpect(jsonPath("$.labelId").value(1))
				.andExpect(jsonPath("$.isDeadline").value(true))
				.andExpect(jsonPath("$.note").value("Nộp cho tổ trưởng"));
	}

	@Test
	void blankTitleIs400() throws Exception {
		send(post("/api/tasks"), "{\"title\":\"   \"}").andExpect(status().isBadRequest());
		send(post("/api/tasks"), "{}").andExpect(status().isBadRequest());
	}

	@Test
	void endBeforeStartIs400() throws Exception {
		send(post("/api/tasks"), "{\"title\":\"X\",\"startTime\":\"17:30\",\"endTime\":\"17:00\"}").andExpect(status().isBadRequest());
		send(post("/api/tasks"), "{\"title\":\"X\",\"endTime\":\"17:00\"}").andExpect(status().isBadRequest());
	}

	@Test
	void remindMinutesNotInAllowedSetIs400() throws Exception {
		send(post("/api/tasks"), "{\"title\":\"X\",\"startTime\":\"17:30\",\"remindMinutes\":20}").andExpect(status().isBadRequest());
	}

	@Test
	void badValuesAre400() throws Exception {
		send(post("/api/tasks"), "{\"title\":\"X\",\"startTime\":\"25:00\"}").andExpect(status().isBadRequest());
		send(post("/api/tasks"), "{\"title\":\"X\",\"date\":\"8/12\"}").andExpect(status().isBadRequest());
		send(post("/api/tasks"), "{\"title\":\"X\",\"labelId\":99}").andExpect(status().isBadRequest());
	}

	@Test
	void markDoneAndUndo() throws Exception {
		long id = create("{\"title\":\"Soạn giáo án\"}");
		send(patch("/api/tasks/" + id), "{\"done\":true}").andExpect(jsonPath("$.done").value(true));
		send(patch("/api/tasks/" + id), "{\"done\":false}").andExpect(jsonPath("$.done").value(false));
	}

	@Test
	void postponeChangesDateOnly() throws Exception {
		long id = create("{\"title\":\"Soạn giáo án\",\"startTime\":\"08:00\",\"note\":\"giữ\"}");
		send(patch("/api/tasks/" + id), "{\"date\":\"2026-12-09\"}")
				.andExpect(jsonPath("$.date").value("2026-12-09"))
				.andExpect(jsonPath("$.startTime").value("08:00"))
				.andExpect(jsonPath("$.note").value("giữ"));
	}

	@Test
	void patchNullClearsField() throws Exception {
		long id = create("{\"title\":\"X\",\"startTime\":\"08:00\",\"labelId\":2}");
		send(patch("/api/tasks/" + id), "{\"labelId\":null,\"startTime\":null}")
				.andExpect(jsonPath("$.labelId").isEmpty())
				.andExpect(jsonPath("$.startTime").isEmpty());
	}

	@Test
	void patchValidatesMergedTimes() throws Exception {
		long id = create("{\"title\":\"X\",\"startTime\":\"17:30\",\"endTime\":\"18:30\"}");
		send(patch("/api/tasks/" + id), "{\"startTime\":\"19:00\"}").andExpect(status().isBadRequest());
	}

	@Test
	void deleteTask() throws Exception {
		long id = create("{\"title\":\"X\"}");
		mvc.perform(delete("/api/tasks/" + id).cookie(sid)).andExpect(status().isNoContent());
		send(patch("/api/tasks/" + id), "{\"done\":true}").andExpect(status().isNotFound());
	}

	@Test
	void putDayNoteUpserts() throws Exception {
		send(put("/api/days/2026-12-08/note"), "{\"content\":\"Mang sổ điểm\"}").andExpect(status().isNoContent());
		send(put("/api/days/2026-12-08/note"), "{\"content\":\"Mang sổ điểm và bút đỏ\"}").andExpect(status().isNoContent());
		assertThat(jdbc.queryForObject("select content from day_note where date = '2026-12-08'", String.class))
				.isEqualTo("Mang sổ điểm và bút đỏ");
	}
}
