package app.thoigian.task.service;

import app.thoigian.task.dto.ItemDto;
import app.thoigian.task.entity.Series;
import app.thoigian.task.entity.Task;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Tính các buổi của một chuỗi lặp trong khoảng [from, to] theo ngày hiển thị thật. */
public final class OccurrenceExpander {
	private OccurrenceExpander() {}

	/**
	 * @param overrides mọi override của chuỗi có occurrenceDate hoặc date nằm trong khoảng
	 */
	public static List<ItemDto> expand(Series s, List<Task> overrides, LocalDate from, LocalDate to) {
		Map<LocalDate, Task> byOccurrence = overrides.stream()
				.collect(Collectors.toMap(t -> t.occurrenceDate, Function.identity()));
		List<ItemDto> out = new ArrayList<>();
		for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
			if (!s.occursOn(d)) continue;
			Task o = byOccurrence.get(d);
			if (o == null) out.add(virtual(s, d));
			else if (!o.cancelled && inRange(o.date, from, to)) out.add(ItemDto.of(o, s.weekdayList()));
		}
		// Buổi được dời vào khoảng này từ một ngày gốc nằm ngoài khoảng
		for (Task o : overrides) {
			if (!o.cancelled && inRange(o.date, from, to) && !inRange(o.occurrenceDate, from, to)) {
				out.add(ItemDto.of(o, s.weekdayList()));
			}
		}
		return out;
	}

	/** Bản override mới cho một buổi, chép giá trị hiện tại của chuỗi. */
	public static Task newOverride(Series s, LocalDate occurrenceDate, Instant now) {
		Task t = new Task(s.title, occurrenceDate, now);
		t.seriesId = s.id;
		t.occurrenceDate = occurrenceDate;
		t.startTime = s.startTime;
		t.endTime = s.endTime;
		t.labelId = s.labelId;
		t.remindMinutes = s.remindMinutes;
		t.note = s.note;
		return t;
	}

	private static ItemDto virtual(Series s, LocalDate d) {
		return ItemDto.of(newOverride(s, d, null), s.weekdayList());
	}

	private static boolean inRange(LocalDate d, LocalDate from, LocalDate to) {
		return !d.isBefore(from) && !d.isAfter(to);
	}
}
