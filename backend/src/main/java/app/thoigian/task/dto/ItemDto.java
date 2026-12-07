package app.thoigian.task.dto;

import app.thoigian.task.entity.Task;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Một dòng trên màn hình: việc một lần hoặc một buổi lặp. Tên trường khớp frontend/src/api/types.ts. */
public record ItemDto(
		Long taskId,
		Long seriesId,
		LocalDate occurrenceDate,
		List<Integer> repeatWeekdays,
		LocalDate date,
		String title,
		String startTime,
		String endTime,
		Long labelId,
		boolean isDeadline,
		Integer remindMinutes,
		String note,
		boolean done
) {
	public static ItemDto of(Task t, List<Integer> repeatWeekdays) {
		return new ItemDto(t.id, t.seriesId, t.occurrenceDate, repeatWeekdays, t.date, t.title,
				hhmm(t.startTime), hhmm(t.endTime), t.labelId, t.isDeadline, t.remindMinutes, t.note, t.doneAt != null);
	}

	public static String hhmm(LocalTime t) {
		return t == null ? null : t.toString().substring(0, 5);
	}
}
