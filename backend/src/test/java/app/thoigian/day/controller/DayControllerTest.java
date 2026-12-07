package app.thoigian.day.controller;

import app.thoigian.IntegrationTest;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DayControllerTest extends IntegrationTest {
	Cookie sid;

	@BeforeEach
	void login() throws Exception { sid = loginCookie(); }

	ResultActions get(String url) throws Exception {
		return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(url).cookie(sid));
	}

	String create(String json) throws Exception {
		return mvc.perform(post("/api/tasks").cookie(sid).contentType(MediaType.APPLICATION_JSON).content(json))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
	}

	long seriesIdOf(String body) { return Long.parseLong(body.replaceAll(".*\"seriesId\":(\\d+).*", "$1")); }

	long taskIdOf(String body) { return Long.parseLong(body.replaceAll(".*\"taskId\":(\\d+).*", "$1")); }

	void patchJson(String url, String json) throws Exception {
		mvc.perform(patch(url).cookie(sid).contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().isOk());
	}

	@Test
	void todayUsesVietnamDateOnUtcServer() throws Exception {
		clock.set(Instant.parse("2026-12-07T23:30:00Z"));
		get("/api/today").andExpect(status().isOk()).andExpect(jsonPath("$.date").value("2026-12-08"));
	}

	@Test
	void overdueHasPastUndoneOneOffsAndDeadlinesOnly() throws Exception {
		create("{\"title\":\"Deadline 07\",\"date\":\"2026-12-07\",\"isDeadline\":true}");
		create("{\"title\":\"Không giờ 05\",\"date\":\"2026-12-05\"}");
		create("{\"title\":\"Có giờ 06\",\"date\":\"2026-12-06\",\"startTime\":\"15:00\"}");
		patchJson("/api/tasks/" + taskIdOf(create("{\"title\":\"Xong 06\",\"date\":\"2026-12-06\"}")), "{\"done\":true}");
		create("{\"title\":\"Lặp\",\"date\":\"2026-12-07\",\"repeatWeekdays\":[1]}");
		clock.setVn("2026-12-08T10:00:00");
		get("/api/today").andExpect(jsonPath("$.overdue[*].title", contains("Không giờ 05", "Có giờ 06", "Deadline 07")));
	}

	@Test
	void overdueNotRepeatedInItems() throws Exception {
		create("{\"title\":\"Cũ\",\"date\":\"2026-12-05\"}");
		create("{\"title\":\"Hôm nay\"}");
		get("/api/today")
				.andExpect(jsonPath("$.overdue[*].title", contains("Cũ")))
				.andExpect(jsonPath("$.items[*].title", contains("Hôm nay")));
	}

	@Test
	void upcomingDeadlinesWithin14Days() throws Exception {
		create("{\"title\":\"Bài hội khoa\",\"date\":\"2026-12-11\",\"isDeadline\":true}");
		create("{\"title\":\"Nộp hôm nay\",\"date\":\"2026-12-08\",\"isDeadline\":true}");
		create("{\"title\":\"Còn 14 ngày\",\"date\":\"2026-12-22\",\"isDeadline\":true}");
		create("{\"title\":\"Còn 15 ngày\",\"date\":\"2026-12-23\",\"isDeadline\":true}");
		patchJson("/api/tasks/" + taskIdOf(create("{\"title\":\"Đã xong\",\"date\":\"2026-12-10\",\"isDeadline\":true}")), "{\"done\":true}");
		create("{\"title\":\"Việc thường\",\"date\":\"2026-12-09\"}");
		get("/api/today")
				.andExpect(jsonPath("$.deadlines[*].item.title", contains("Nộp hôm nay", "Bài hội khoa", "Còn 14 ngày")))
				.andExpect(jsonPath("$.deadlines[0].daysLeft").value(0))
				.andExpect(jsonPath("$.deadlines[1].daysLeft").value(3))
				.andExpect(jsonPath("$.deadlines[2].daysLeft").value(14));
	}

	@Test
	void itemsSortedTimedThenUntimed() throws Exception {
		create("{\"title\":\"Soạn giáo án\"}");
		create("{\"title\":\"Tiệm sách\",\"startTime\":\"19:30\"}");
		create("{\"title\":\"Dạy ở trường\",\"startTime\":\"07:00\"}");
		create("{\"title\":\"Chấm bài\"}");
		get("/api/today").andExpect(jsonPath("$.items[*].title",
				contains("Dạy ở trường", "Tiệm sách", "Soạn giáo án", "Chấm bài")));
	}

	@Test
	void todayAndDayIncludeNote() throws Exception {
		mvc.perform(put("/api/days/2026-12-08/note").cookie(sid).contentType(MediaType.APPLICATION_JSON)
				.content("{\"content\":\"Mang sổ điểm\"}")).andExpect(status().isNoContent());
		get("/api/today").andExpect(jsonPath("$.note").value("Mang sổ điểm"));
		get("/api/days/2026-12-08").andExpect(jsonPath("$.note").value("Mang sổ điểm"));
		get("/api/days/2026-12-09").andExpect(jsonPath("$.note").value("")).andExpect(jsonPath("$.items", hasSize(0)));
	}

	@Test
	void dayReturnsThatDaysItems() throws Exception {
		create("{\"title\":\"Họp tổ\",\"date\":\"2026-12-10\",\"startTime\":\"17:00\",\"endTime\":\"18:00\"}");
		get("/api/days/2026-12-10").andExpect(jsonPath("$.date").value("2026-12-10"))
				.andExpect(jsonPath("$.items[0].title").value("Họp tổ"))
				.andExpect(jsonPath("$.items[0].endTime").value("18:00"));
	}

	@Test
	void weekReturnsSevenDaysMondayFirst() throws Exception {
		create("{\"title\":\"Dạy thêm\",\"date\":\"2026-12-07\",\"startTime\":\"17:30\",\"repeatWeekdays\":[1,3,5]}");
		get("/api/week?start=2026-12-07")
				.andExpect(jsonPath("$.days", hasSize(7)))
				.andExpect(jsonPath("$.days[0].date").value("2026-12-07"))
				.andExpect(jsonPath("$.days[6].date").value("2026-12-13"))
				.andExpect(jsonPath("$.days[0].items", hasSize(1)))
				.andExpect(jsonPath("$.days[1].items", hasSize(0)))
				.andExpect(jsonPath("$.days[2].items[0].title").value("Dạy thêm"))
				.andExpect(jsonPath("$.days[0].note").value(""));
	}

	@Test
	void weekRejectsNonMonday() throws Exception {
		get("/api/week?start=2026-12-08").andExpect(status().isBadRequest());
	}

	@Test
	void movedOccurrenceAcrossWeeksViaHttp() throws Exception {
		long sidSeries = seriesIdOf(create("{\"title\":\"Dạy thêm\",\"date\":\"2026-12-07\",\"startTime\":\"17:30\",\"repeatWeekdays\":[1,3,5]}"));
		patchJson("/api/series/" + sidSeries + "/occurrences/2026-12-09?scope=THIS", "{\"date\":\"2026-12-17\"}");
		get("/api/week?start=2026-12-07").andExpect(jsonPath("$.days[2].items", hasSize(0)));
		get("/api/week?start=2026-12-14")
				.andExpect(jsonPath("$.days[3].date").value("2026-12-17"))
				.andExpect(jsonPath("$.days[3].items[0].occurrenceDate").value("2026-12-09"));
		clock.setVn("2026-12-09T10:00:00");
		get("/api/today").andExpect(jsonPath("$.items", hasSize(0)));
		get("/api/days/2026-12-09").andExpect(jsonPath("$.items", hasSize(0)));
	}

	@Test
	void movedPastOccurrenceNotOverdue() throws Exception {
		long sidSeries = seriesIdOf(create("{\"title\":\"Dạy thêm\",\"date\":\"2026-12-07\",\"repeatWeekdays\":[3]}"));
		patchJson("/api/series/" + sidSeries + "/occurrences/2026-12-09?scope=THIS", "{\"date\":\"2026-12-07\"}");
		get("/api/today").andExpect(jsonPath("$.overdue", hasSize(0)));
	}

	@Test
	void badDateIs400() throws Exception {
		get("/api/days/8-12-2026").andExpect(status().isBadRequest());
	}
}
