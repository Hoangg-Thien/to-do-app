package app.thoigian.task.service;

import app.thoigian.task.dto.ItemDto;
import app.thoigian.task.entity.Series;
import app.thoigian.task.entity.Task;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OccurrenceExpanderTest {
	static final LocalDate MON_07 = LocalDate.parse("2026-12-07");

	static Series dayThem() {
		Series s = new Series("Dạy thêm", new Integer[]{1, 3, 5}, MON_07);
		s.id = 5L;
		s.startTime = LocalTime.of(17, 30);
		s.remindMinutes = 30;
		return s;
	}

	static Task override(Series s, String occ, String date) {
		Task t = new Task(s.title, LocalDate.parse(date), Instant.EPOCH);
		t.id = 42L;
		t.seriesId = s.id;
		t.occurrenceDate = LocalDate.parse(occ);
		t.startTime = s.startTime;
		return t;
	}

	static List<String> dates(List<ItemDto> items) {
		return items.stream().map(i -> i.date().toString()).toList();
	}

	@Test
	void expandsSelectedWeekdays() {
		var items = OccurrenceExpander.expand(dayThem(), List.of(), MON_07, MON_07.plusDays(6));
		assertThat(dates(items)).containsExactly("2026-12-07", "2026-12-09", "2026-12-11");
		assertThat(items.get(0).taskId()).isNull();
		assertThat(items.get(0).seriesId()).isEqualTo(5L);
		assertThat(items.get(0).startTime()).isEqualTo("17:30");
		assertThat(items.get(0).repeatWeekdays()).containsExactly(1, 3, 5);
		assertThat(items.get(0).done()).isFalse();
	}

	@Test
	void respectsStartAndEndDate() {
		Series s = dayThem();
		s.startDate = LocalDate.parse("2026-12-09");
		s.endDate = LocalDate.parse("2026-12-14");
		var items = OccurrenceExpander.expand(s, List.of(), MON_07, LocalDate.parse("2026-12-20"));
		assertThat(dates(items)).containsExactly("2026-12-09", "2026-12-11", "2026-12-14");
	}

	@Test
	void occurrenceDateIsOriginalDate() {
		var items = OccurrenceExpander.expand(dayThem(), List.of(), MON_07, MON_07.plusDays(6));
		assertThat(items).allSatisfy(i -> assertThat(i.occurrenceDate()).isEqualTo(i.date()));
	}

	@Test
	void overrideReplacesFields() {
		Series s = dayThem();
		Task o = override(s, "2026-12-09", "2026-12-09");
		o.startTime = LocalTime.of(18, 0);
		var items = OccurrenceExpander.expand(s, List.of(o), MON_07, MON_07.plusDays(6));
		assertThat(items.get(1).startTime()).isEqualTo("18:00");
		assertThat(items.get(1).taskId()).isEqualTo(42L);
		assertThat(items.get(1).repeatWeekdays()).containsExactly(1, 3, 5);
		assertThat(items.get(2).startTime()).isEqualTo("17:30");
	}

	@Test
	void cancelledOverrideHidden() {
		Series s = dayThem();
		Task o = override(s, "2026-12-09", "2026-12-09");
		o.cancelled = true;
		assertThat(dates(OccurrenceExpander.expand(s, List.of(o), MON_07, MON_07.plusDays(6))))
				.containsExactly("2026-12-07", "2026-12-11");
	}

	@Test
	void doneOverrideMarksDone() {
		Series s = dayThem();
		Task o = override(s, "2026-12-07", "2026-12-07");
		o.doneAt = Instant.EPOCH;
		assertThat(OccurrenceExpander.expand(s, List.of(o), MON_07, MON_07.plusDays(6)).get(0).done()).isTrue();
	}

	@Test
	void movedOutOfRangeHidden() {
		Series s = dayThem();
		Task o = override(s, "2026-12-09", "2026-12-16");
		assertThat(dates(OccurrenceExpander.expand(s, List.of(o), MON_07, MON_07.plusDays(6))))
				.containsExactly("2026-12-07", "2026-12-11");
	}

	@Test
	void movedIntoRangeShown() {
		Series s = dayThem();
		Task o = override(s, "2026-12-09", "2026-12-16");
		var items = OccurrenceExpander.expand(s, List.of(o), LocalDate.parse("2026-12-14"), LocalDate.parse("2026-12-20"));
		assertThat(dates(items)).containsExactlyInAnyOrder("2026-12-14", "2026-12-16", "2026-12-16", "2026-12-18");
		assertThat(items).filteredOn(i -> i.occurrenceDate().toString().equals("2026-12-09"))
				.singleElement().satisfies(i -> assertThat(i.date().toString()).isEqualTo("2026-12-16"));
	}
}
