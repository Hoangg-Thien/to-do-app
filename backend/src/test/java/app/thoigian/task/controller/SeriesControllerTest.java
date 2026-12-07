package app.thoigian.task.controller;

import app.thoigian.task.dto.ItemDto;
import app.thoigian.task.service.TaskService;

import app.thoigian.IntegrationTest;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Chuỗi "Dạy thêm" T2/T4/T6 17:30 bắt đầu thứ Hai 07/12/2026. */
class SeriesControllerTest extends IntegrationTest {
	@Autowired TaskService service;
	Cookie sid;
	long seriesId;

	@BeforeEach
	void setUp() throws Exception {
		sid = loginCookie();
		clock.setVn("2026-12-07T08:00:00");
		String body = send(post("/api/tasks"), "{\"title\":\"Dạy thêm\",\"startTime\":\"17:30\",\"repeatWeekdays\":[1,3,5]}")
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		seriesId = Long.parseLong(body.replaceAll(".*\"seriesId\":(\\d+).*", "$1"));
	}

	ResultActions send(MockHttpServletRequestBuilder req, String json) throws Exception {
		return mvc.perform(req.cookie(sid).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	ResultActions edit(String occ, String scope, String json) throws Exception {
		return send(patch("/api/series/" + seriesId + "/occurrences/" + occ + "?scope=" + scope), json);
	}

	List<ItemDto> on(String date) {
		LocalDate d = LocalDate.parse(date);
		return service.itemsBetween(d, d);
	}

	List<ItemDto> between(String from, String to) {
		return service.itemsBetween(LocalDate.parse(from), LocalDate.parse(to));
	}

	@Test
	void createWithRepeatWeekdays() throws Exception {
		send(post("/api/tasks"), "{\"title\":\"Tiệm sách\",\"startTime\":\"19:30\",\"repeatWeekdays\":[6,7]}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.seriesId").isNumber())
				.andExpect(jsonPath("$.taskId").isEmpty())
				.andExpect(jsonPath("$.date").value("2026-12-12"))
				.andExpect(jsonPath("$.occurrenceDate").value("2026-12-12"))
				.andExpect(jsonPath("$.remindMinutes").value(30));
		assertThat(between("2026-12-07", "2026-12-13")).extracting(i -> i.date().toString())
				.containsExactly("2026-12-07", "2026-12-09", "2026-12-11", "2026-12-12", "2026-12-13");
	}

	@Test
	void deadlineCannotRepeat() throws Exception {
		send(post("/api/tasks"), "{\"title\":\"X\",\"isDeadline\":true,\"repeatWeekdays\":[1]}").andExpect(status().isBadRequest());
	}

	@Test
	void itemCarriesSeriesWeekdays() throws Exception {
		send(post("/api/tasks"), "{\"title\":\"Y\",\"repeatWeekdays\":[5,1,3]}").andExpect(jsonPath("$.repeatWeekdays[0]").value(1))
				.andExpect(jsonPath("$.repeatWeekdays[2]").value(5));
		send(post("/api/tasks"), "{\"title\":\"Một lần\"}").andExpect(jsonPath("$.repeatWeekdays").isEmpty());
	}

	@Test
	void editThisOnly() throws Exception {
		edit("2026-12-09", "THIS", "{\"startTime\":\"18:00\"}").andExpect(status().isOk())
				.andExpect(jsonPath("$.taskId").isNumber())
				.andExpect(jsonPath("$.startTime").value("18:00"));
		assertThat(on("2026-12-09").get(0).startTime()).isEqualTo("18:00");
		assertThat(on("2026-12-11").get(0).startTime()).isEqualTo("17:30");
	}

	@Test
	void doneThisOnly() throws Exception {
		edit("2026-12-09", "THIS", "{\"done\":true}").andExpect(jsonPath("$.done").value(true));
		assertThat(on("2026-12-09").get(0).done()).isTrue();
		assertThat(on("2026-12-11").get(0).done()).isFalse();
	}

	@Test
	void doneOrMoveWithFollowingIs400() throws Exception {
		edit("2026-12-09", "FOLLOWING", "{\"done\":true}").andExpect(status().isBadRequest());
		edit("2026-12-09", "FOLLOWING", "{\"date\":\"2026-12-10\"}").andExpect(status().isBadRequest());
	}

	@Test
	void weekdaysWithThisIs400() throws Exception {
		edit("2026-12-09", "THIS", "{\"repeatWeekdays\":[2,4]}").andExpect(status().isBadRequest());
	}

	@Test
	void emptyWeekdaysIs400() throws Exception {
		edit("2026-12-09", "FOLLOWING", "{\"repeatWeekdays\":[]}").andExpect(status().isBadRequest());
	}

	@Test
	void nonOccurrenceDateIs404() throws Exception {
		edit("2026-12-10", "THIS", "{\"startTime\":\"18:00\"}").andExpect(status().isNotFound());
		edit("2026-12-02", "THIS", "{\"startTime\":\"18:00\"}").andExpect(status().isNotFound());
	}

	@Test
	void moveOccurrenceSameWeek() throws Exception {
		edit("2026-12-09", "THIS", "{\"date\":\"2026-12-10\"}").andExpect(jsonPath("$.date").value("2026-12-10"))
				.andExpect(jsonPath("$.occurrenceDate").value("2026-12-09"));
		assertThat(on("2026-12-09")).isEmpty();
		assertThat(on("2026-12-10")).singleElement().satisfies(i -> {
			assertThat(i.title()).isEqualTo("Dạy thêm");
			assertThat(i.occurrenceDate()).isEqualTo(LocalDate.parse("2026-12-09"));
		});
	}

	@Test
	void moveOccurrenceToNextWeek() throws Exception {
		edit("2026-12-09", "THIS", "{\"date\":\"2026-12-17\"}").andExpect(status().isOk());
		assertThat(between("2026-12-07", "2026-12-13")).extracting(i -> i.date().toString())
				.containsExactly("2026-12-07", "2026-12-11");
		assertThat(on("2026-12-17")).singleElement()
				.satisfies(i -> assertThat(i.occurrenceDate()).isEqualTo(LocalDate.parse("2026-12-09")));
	}

	@Test
	void movedOccurrenceShownEvenAfterSeriesEnded() throws Exception {
		edit("2026-12-09", "THIS", "{\"date\":\"2026-12-22\"}");
		mvc.perform(delete("/api/series/" + seriesId + "/occurrences/2026-12-11?scope=FOLLOWING").cookie(sid))
				.andExpect(status().isNoContent());
		assertThat(on("2026-12-22")).singleElement()
				.satisfies(i -> assertThat(i.occurrenceDate()).isEqualTo(LocalDate.parse("2026-12-09")));
	}

	@Test
	void editMovedOccurrenceUsesOriginalDate() throws Exception {
		edit("2026-12-09", "THIS", "{\"date\":\"2026-12-16\"}");
		edit("2026-12-09", "THIS", "{\"startTime\":\"18:00\"}").andExpect(jsonPath("$.date").value("2026-12-16"));
		// Ngày 16 có hai buổi: buổi gốc 09 đã dời sang (18:00) và buổi của chính ngày 16 (17:30)
		assertThat(on("2026-12-16")).extracting(ItemDto::startTime).containsExactly("17:30", "18:00");
		// Gọi theo ngày 16 là sửa buổi gốc của ngày 16, không đụng buổi đã dời
		edit("2026-12-16", "THIS", "{\"note\":\"phòng 2\"}").andExpect(jsonPath("$.occurrenceDate").value("2026-12-16"));
		assertThat(on("2026-12-16")).filteredOn(i -> i.occurrenceDate().toString().equals("2026-12-09"))
				.singleElement().satisfies(i -> assertThat(i.note()).isNull());
	}

	@Test
	void moveBackToOriginalDate() throws Exception {
		edit("2026-12-09", "THIS", "{\"date\":\"2026-12-16\"}");
		edit("2026-12-09", "THIS", "{\"date\":\"2026-12-09\"}");
		assertThat(on("2026-12-09")).hasSize(1);
		assertThat(jdbc.queryForObject("select count(*) from task where series_id = ? and occurrence_date = '2026-12-09'",
				Integer.class, seriesId)).isEqualTo(1);
	}

	@Test
	void editFollowingSplitsSeries() throws Exception {
		edit("2026-12-07", "THIS", "{\"done\":true}");
		edit("2026-12-11", "THIS", "{\"note\":\"sẽ bị bỏ\"}");
		edit("2026-12-09", "FOLLOWING", "{\"startTime\":\"18:00\"}").andExpect(status().isOk())
				.andExpect(jsonPath("$.date").value("2026-12-09"));
		var items = between("2026-12-07", "2026-12-14");
		assertThat(items).extracting(i -> i.date() + " " + i.startTime() + " " + i.done())
				.containsExactly("2026-12-07 17:30 true", "2026-12-09 18:00 false", "2026-12-11 18:00 false", "2026-12-14 18:00 false");
		long newId = items.get(1).seriesId();
		assertThat(newId).isNotEqualTo(seriesId);
		assertThat(items.subList(1, 4)).allSatisfy(i -> assertThat(i.seriesId()).isEqualTo(newId));
		assertThat(items.get(2).note()).isNull();
	}

	@Test
	void editFollowingOnFirstOccurrenceLeavesNoEmptySeries() throws Exception {
		edit("2026-12-07", "FOLLOWING", "{\"title\":\"Dạy kèm\"}").andExpect(status().isOk());
		assertThat(jdbc.queryForObject("select count(*) from series", Integer.class)).isEqualTo(1);
		assertThat(on("2026-12-07").get(0).title()).isEqualTo("Dạy kèm");
	}

	@Test
	void editFollowingCanChangeWeekdays() throws Exception {
		edit("2026-12-09", "FOLLOWING", "{\"repeatWeekdays\":[2,4]}").andExpect(status().isOk())
				.andExpect(jsonPath("$.date").value("2026-12-10"));
		var items = between("2026-12-07", "2026-12-13");
		assertThat(items).extracting(i -> i.date().toString()).containsExactly("2026-12-07", "2026-12-10");
		assertThat(items.get(1).repeatWeekdays()).containsExactly(2, 4);
		assertThat(on("2026-12-15")).hasSize(1);
	}

	@Test
	void editFollowingDropsMovedOverrides() throws Exception {
		edit("2026-12-11", "THIS", "{\"date\":\"2026-12-12\"}");
		edit("2026-12-09", "FOLLOWING", "{\"startTime\":\"18:00\"}");
		assertThat(on("2026-12-12")).isEmpty();
		assertThat(on("2026-12-11")).singleElement().satisfies(i -> assertThat(i.startTime()).isEqualTo("18:00"));
	}

	@Test
	void deleteThisOnly() throws Exception {
		mvc.perform(delete("/api/series/" + seriesId + "/occurrences/2026-12-09?scope=THIS").cookie(sid))
				.andExpect(status().isNoContent());
		assertThat(between("2026-12-07", "2026-12-13")).extracting(i -> i.date().toString())
				.containsExactly("2026-12-07", "2026-12-11");
		edit("2026-12-09", "THIS", "{\"note\":\"x\"}").andExpect(status().isNotFound());
	}

	@Test
	void deleteFollowing() throws Exception {
		mvc.perform(delete("/api/series/" + seriesId + "/occurrences/2026-12-09?scope=FOLLOWING").cookie(sid))
				.andExpect(status().isNoContent());
		assertThat(between("2026-12-07", "2026-12-20")).extracting(i -> i.date().toString()).containsExactly("2026-12-07");
	}

	@Test
	void deleteFollowingFromFirstRemovesSeries() throws Exception {
		mvc.perform(delete("/api/series/" + seriesId + "/occurrences/2026-12-07?scope=FOLLOWING").cookie(sid))
				.andExpect(status().isNoContent());
		assertThat(jdbc.queryForObject("select count(*) from series", Integer.class)).isZero();
	}

	@Test
	void oneOffTasksAndOccurrencesSortedTimedFirst() throws Exception {
		send(post("/api/tasks"), "{\"title\":\"Soạn giáo án\",\"date\":\"2026-12-09\"}");
		send(post("/api/tasks"), "{\"title\":\"Dạy ở trường\",\"date\":\"2026-12-09\",\"startTime\":\"07:00\"}");
		assertThat(on("2026-12-09")).extracting(ItemDto::title).containsExactly("Dạy ở trường", "Dạy thêm", "Soạn giáo án");
	}

	@Test
	void oneOffPatchEndpointRejectsOverrides() throws Exception {
		String body = edit("2026-12-09", "THIS", "{\"note\":\"x\"}").andReturn().getResponse().getContentAsString();
		long taskId = Long.parseLong(body.replaceAll(".*\"taskId\":(\\d+).*", "$1"));
		send(patch("/api/tasks/" + taskId), "{\"done\":true}").andExpect(status().isNotFound());
	}
}
