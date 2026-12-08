package app.thoigian.reminder.service;

import app.thoigian.reminder.dto.Notice;
import app.thoigian.task.dto.ItemDto;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReminderPlannerTest {
	static final LocalDate D8 = LocalDate.of(2026, 12, 8), D9 = D8.plusDays(1);
	static final LocalTime MORNING = LocalTime.of(6, 30);
	final ReminderPlanner planner = new ReminderPlanner();

	static ItemDto task(long id, LocalDate date, String title, String start, Integer remind) {
		return new ItemDto(id, null, null, null, date, title, start, null, null, false, remind, null, false);
	}

	static ItemDto occurrence(Long taskId, long seriesId, LocalDate occurrenceDate, LocalDate date, String title, String start, Integer remind, String note) {
		return new ItemDto(taskId, seriesId, occurrenceDate, List.of(3), date, title, start, null, null, false, remind, note, false);
	}

	static ItemDto deadline(long id, LocalDate date, String title) {
		return new ItemDto(id, null, null, null, date, title, null, null, null, true, null, null, false);
	}

	static LocalDateTime at(LocalDate d, int h, int m) { return d.atTime(h, m); }

	List<Notice> due(LocalDateTime from, LocalDateTime to, List<ItemDto> items) {
		return planner.due(from, to, items, List.of(), to.toLocalDate(), MORNING);
	}

	@Test
	void timedReminderAt30MinBefore() {
		List<Notice> n = due(at(D8, 16, 59), at(D8, 17, 0), List.of(task(1, D8, "Dạy thêm", "17:30", 30)));
		assertThat(n).singleElement().satisfies(x -> {
			assertThat(x.title()).isEqualTo("17:30 Dạy thêm");
			assertThat(x.body()).isEqualTo("Còn 30 phút nữa");
			assertThat(x.key()).isEqualTo("task:1:2026-12-08:17:30:30");
			assertThat(x.url()).isEqualTo("/");
		});
		assertThat(due(at(D8, 16, 29), at(D8, 16, 30), List.of(task(1, D8, "Dạy thêm", "17:30", 60))))
				.singleElement().extracting(Notice::body).isEqualTo("Còn 1 tiếng nữa");
	}

	@Test
	void windowExcludesFromIncludesTo() {
		List<ItemDto> items = List.of(task(1, D8, "Dạy thêm", "17:30", 30));
		assertThat(due(at(D8, 17, 0), at(D8, 17, 10), items)).isEmpty();
		assertThat(due(at(D8, 16, 50), at(D8, 17, 0), items)).hasSize(1);
	}

	@Test
	void crossesMidnight() {
		List<Notice> n = planner.due(at(D8, 23, 44), at(D8, 23, 45), List.of(task(2, D9, "Trực", "00:15", 30)), List.of(), D8, MORNING);
		assertThat(n).singleElement().extracting(Notice::title).isEqualTo("00:15 Trực");
	}

	@Test
	void doneOrNoRemindOrUntimedSkipped() {
		ItemDto done = new ItemDto(3L, null, null, null, D8, "Xong rồi", "17:30", null, null, false, 30, null, true);
		List<Notice> n = due(at(D8, 16, 0), at(D8, 17, 15), List.of(done, task(4, D8, "Không nhắc", "17:30", null), task(5, D8, "Không giờ", null, null)));
		assertThat(n).isEmpty();
	}

	@Test
	void morningSummary() {
		List<ItemDto> items = List.of(
				task(1, D8, "Dạy ở trường", "07:00", 30),
				occurrence(null, 5, D8, D8, "Dạy thêm", "17:30", 30, null),
				task(3, D8, "Soạn giáo án", null, null),
				task(9, D9, "Việc ngày mai", "08:00", 30));
		List<Notice> n = planner.due(at(D8, 6, 29), at(D8, 6, 30), items, List.of(deadline(7, LocalDate.of(2026, 12, 11), "Bài hội khoa")), D8, MORNING);
		// 07:00 nhắc trước 30 phút cũng rơi vào 06:30, nên chỉ lấy bản tóm tắt ra kiểm
		assertThat(n).hasSize(2).filteredOn(x -> x.key().startsWith("morning:")).singleElement().satisfies(x -> {
			assertThat(x.key()).isEqualTo("morning:2026-12-08");
			assertThat(x.title()).isEqualTo("Hôm nay, Thứ Ba 8/12");
			assertThat(x.body()).contains("2 lịch, 1 việc", "07:00 Dạy ở trường", "17:30 Dạy thêm", "Bài hội khoa: còn 3 ngày")
					.doesNotContain("Việc ngày mai");
			assertThat(x.url()).isEqualTo("/");
		});
	}

	@Test
	void deadlineNagsOnlyAt3And1Days() {
		List<ItemDto> deadlines = List.of(deadline(7, D8.plusDays(2), "Còn hai ngày"), deadline(8, D9, "Nộp điểm"));
		String body = planner.due(at(D8, 6, 29), at(D8, 6, 30), List.of(), deadlines, D8, MORNING).getFirst().body();
		assertThat(body).contains("Nộp điểm: còn 1 ngày").doesNotContain("Còn hai ngày");
	}

	@Test
	void emptyDayStillSendsSummary() {
		assertThat(planner.due(at(D8, 6, 29), at(D8, 6, 30), List.of(), List.of(), D8, MORNING))
				.singleElement().extracting(Notice::body).isEqualTo("Hôm nay chưa có lịch nào.");
	}

	@Test
	void morningTimeChange() {
		LocalTime t = LocalTime.of(7, 15);
		assertThat(planner.due(at(D8, 6, 29), at(D8, 6, 30), List.of(), List.of(), D8, t)).isEmpty();
		assertThat(planner.due(at(D8, 7, 14), at(D8, 7, 15), List.of(), List.of(), D8, t)).hasSize(1);
	}

	@Test
	void seriesKeyUsesOccurrenceDate() {
		ItemDto virtual = occurrence(null, 5, D9, D9, "Dạy thêm", "17:30", 30, null);
		ItemDto override = occurrence(42L, 5, D9, D9, "Dạy thêm", "17:30", 30, "mang sách");
		String k1 = due(at(D9, 16, 59), at(D9, 17, 0), List.of(virtual)).getFirst().key();
		String k2 = due(at(D9, 16, 59), at(D9, 17, 0), List.of(override)).getFirst().key();
		assertThat(k1).isEqualTo("series:5:2026-12-09:2026-12-09:17:30:30").isEqualTo(k2);
	}

	@Test
	void movedOccurrenceGetsNewKey() {
		LocalDate d10 = D9.plusDays(1);
		ItemDto moved = occurrence(43L, 5, D9, d10, "Dạy thêm", "17:30", 30, null);
		assertThat(due(at(d10, 16, 59), at(d10, 17, 0), List.of(moved))).singleElement()
				.extracting(Notice::key).isEqualTo("series:5:2026-12-09:2026-12-10:17:30:30");
	}
}
