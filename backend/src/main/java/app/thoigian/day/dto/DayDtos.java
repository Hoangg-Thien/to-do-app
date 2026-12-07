package app.thoigian.day.dto;

import app.thoigian.task.dto.ItemDto;

import java.time.LocalDate;
import java.util.List;

/** Dữ liệu cho màn ngày và màn tuần. Tên trường khớp frontend/src/api/types.ts. */
public final class DayDtos {
	private DayDtos() {}

	public record Deadline(ItemDto item, long daysLeft) {}

	public record Today(LocalDate date, List<ItemDto> overdue, List<Deadline> deadlines, List<ItemDto> items, String note) {}

	public record Day(LocalDate date, List<ItemDto> items, String note) {}

	public record Week(List<Day> days) {}
}
