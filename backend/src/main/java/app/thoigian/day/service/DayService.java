package app.thoigian.day.service;

import app.thoigian.day.dto.DayDtos.Day;
import app.thoigian.day.dto.DayDtos.Deadline;
import app.thoigian.day.dto.DayDtos.Today;
import app.thoigian.day.dto.DayDtos.Week;
import app.thoigian.day.repository.DayNoteRepository;
import app.thoigian.task.dto.ItemDto;
import app.thoigian.task.service.TaskService;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static app.thoigian.task.dto.TaskInput.bad;

@Service
public class DayService {
	static final int DEADLINE_HORIZON_DAYS = 14;

	private final TaskService tasks;
	private final DayNoteRepository notes;

	public DayService(TaskService tasks, DayNoteRepository notes) {
		this.tasks = tasks;
		this.notes = notes;
	}

	public Today today() {
		LocalDate today = tasks.today();
		List<Deadline> deadlines = tasks.openDeadlinesBetween(today, today.plusDays(DEADLINE_HORIZON_DAYS)).stream()
				.map(i -> new Deadline(i, ChronoUnit.DAYS.between(today, i.date()))).toList();
		return new Today(today, tasks.overdue(today), deadlines, tasks.itemsBetween(today, today), notes.contentOf(today));
	}

	public Day day(LocalDate date) {
		return new Day(date, tasks.itemsBetween(date, date), notes.contentOf(date));
	}

	public Week week(LocalDate monday) {
		if (monday.getDayOfWeek() != DayOfWeek.MONDAY) throw bad("start phải là thứ Hai");
		Map<LocalDate, List<ItemDto>> byDate = tasks.itemsBetween(monday, monday.plusDays(6)).stream()
				.collect(Collectors.groupingBy(ItemDto::date));
		return new Week(monday.datesUntil(monday.plusDays(7))
				.map(d -> new Day(d, byDate.getOrDefault(d, List.of()), "")).toList());
	}
}
