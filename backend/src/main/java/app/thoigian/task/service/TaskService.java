package app.thoigian.task.service;

import app.thoigian.task.dto.ItemDto;
import app.thoigian.task.dto.TaskInput;
import app.thoigian.task.entity.Series;
import app.thoigian.task.entity.Task;
import app.thoigian.task.repository.SeriesRepository;
import app.thoigian.task.repository.TaskRepository;

import app.thoigian.label.repository.LabelRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static app.thoigian.task.dto.TaskInput.bad;

@Service
public class TaskService {
	static final int DEFAULT_REMIND = 30;

	public enum Scope { THIS, FOLLOWING }

	private final TaskRepository tasks;
	private final SeriesRepository series;
	private final LabelRepository labels;
	private final Clock clock;

	public TaskService(TaskRepository tasks, SeriesRepository series, LabelRepository labels, Clock clock) {
		this.tasks = tasks;
		this.series = series;
		this.labels = labels;
		this.clock = clock;
	}

	public LocalDate today() { return LocalDate.now(clock); }

	/** Việc một lần và buổi lặp có ngày hiển thị trong [from, to]: theo ngày, việc có giờ trước theo giờ, rồi việc không giờ. */
	@Transactional(readOnly = true)
	public List<ItemDto> itemsBetween(LocalDate from, LocalDate to) {
		List<ItemDto> out = new ArrayList<>();
		for (Task t : tasks.findBySeriesIdIsNullAndDateBetweenOrderByCreatedAtAscIdAsc(from, to)) out.add(ItemDto.of(t, null));
		Map<Long, List<Task>> overrides = tasks.overridesBetween(from, to).stream()
				.collect(Collectors.groupingBy(t -> t.seriesId));
		// shortcut: đọc mọi chuỗi mỗi lần, ổn với vài chục chuỗi của một người dùng; nhiều hơn thì lọc theo khoảng ngày trong SQL
		for (Series s : series.findAll(org.springframework.data.domain.Sort.by("id"))) {
			out.addAll(OccurrenceExpander.expand(s, overrides.getOrDefault(s.id, List.of()), from, to));
		}
		out.sort(Comparator.comparing(ItemDto::date)
				.thenComparing(ItemDto::startTime, Comparator.nullsLast(Comparator.naturalOrder())));
		return out;
	}

	@Transactional(readOnly = true)
	public List<ItemDto> overdue(LocalDate today) {
		return tasks.overdue(today).stream().map(t -> ItemDto.of(t, null)).toList();
	}

	@Transactional(readOnly = true)
	public List<ItemDto> openDeadlinesBetween(LocalDate from, LocalDate to) {
		return tasks.openDeadlinesBetween(from, to).stream().map(t -> ItemDto.of(t, null)).toList();
	}

	@Transactional
	public ItemDto create(TaskInput in) {
		String title = in.title();
		LocalDate date = in.has("date") && in.date() != null ? in.date() : today();
		List<Integer> weekdays = in.repeatWeekdays();
		if (!weekdays.isEmpty()) return createSeries(title, date, weekdays, in);
		Task t = new Task(title, date, clock.instant());
		applyFields(t, in);
		if (t.startTime != null && !in.has("remindMinutes")) t.remindMinutes = DEFAULT_REMIND;
		validate(t.startTime, t.endTime);
		return ItemDto.of(tasks.save(t), null);
	}

	private ItemDto createSeries(String title, LocalDate date, List<Integer> weekdays, TaskInput in) {
		if (in.has("isDeadline") && in.bool("isDeadline")) throw bad("Deadline không lặp được");
		Series s = new Series(title, weekdays.toArray(Integer[]::new), date);
		applySeriesFields(s, in);
		if (s.startTime != null && !in.has("remindMinutes")) s.remindMinutes = DEFAULT_REMIND;
		validate(s.startTime, s.endTime);
		series.save(s);
		return firstOccurrence(s);
	}

	@Transactional
	public ItemDto update(long id, TaskInput in) {
		Task t = oneOff(id);
		if (in.has("title")) t.title = in.title();
		if (in.has("date")) t.date = requiredDate(in);
		applyFields(t, in);
		validate(t.startTime, t.endTime);
		return ItemDto.of(t, null);
	}

	@Transactional
	public void delete(long id) {
		tasks.delete(oneOff(id));
	}

	@Transactional
	public ItemDto editOccurrence(long seriesId, LocalDate occurrenceDate, Scope scope, TaskInput in) {
		Series s = occurrenceOf(seriesId, occurrenceDate);
		if (in.has("isDeadline") && in.bool("isDeadline")) throw bad("Deadline không lặp được");
		if (scope == Scope.THIS) {
			if (in.has("repeatWeekdays")) throw bad("Đổi thứ lặp chỉ dùng được với 'Từ giờ về sau'");
			Task o = tasks.findBySeriesIdAndOccurrenceDate(seriesId, occurrenceDate)
					.orElseGet(() -> OccurrenceExpander.newOverride(s, occurrenceDate, clock.instant()));
			if (o.cancelled) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
			if (in.has("title")) o.title = in.title();
			if (in.has("date")) o.date = requiredDate(in);
			applyFields(o, in);
			validate(o.startTime, o.endTime);
			return ItemDto.of(tasks.save(o), s.weekdayList());
		}
		if (in.has("done") || in.has("date")) throw bad("Đánh xong hoặc dời ngày chỉ dùng được với 'Chỉ lần này'");
		Series next = s.copyFrom(occurrenceDate);
		if (in.has("title")) next.title = in.title();
		if (in.has("repeatWeekdays")) {
			List<Integer> weekdays = in.repeatWeekdays();
			if (weekdays.isEmpty()) throw bad("Phải chọn ít nhất một thứ");
			next.weekdays = weekdays.toArray(Integer[]::new);
		}
		applySeriesFields(next, in);
		validate(next.startTime, next.endTime);
		endBefore(s, occurrenceDate);
		series.save(next);
		return firstOccurrence(next);
	}

	@Transactional
	public void deleteOccurrence(long seriesId, LocalDate occurrenceDate, Scope scope) {
		Series s = occurrenceOf(seriesId, occurrenceDate);
		if (scope == Scope.FOLLOWING) {
			endBefore(s, occurrenceDate);
			return;
		}
		Task o = tasks.findBySeriesIdAndOccurrenceDate(seriesId, occurrenceDate)
				.orElseGet(() -> OccurrenceExpander.newOverride(s, occurrenceDate, clock.instant()));
		o.cancelled = true;
		tasks.save(o);
	}

	/** Chuỗi kết thúc trước ngày from; buổi sửa riêng từ ngày đó bị bỏ; chuỗi rỗng thì xóa hẳn. */
	private void endBefore(Series s, LocalDate from) {
		tasks.deleteOverridesFrom(s.id, from);
		s = series.findById(s.id).orElseThrow();
		s.endDate = from.minusDays(1);
		if (s.endDate.isBefore(s.startDate)) series.delete(s);
		else series.save(s);
	}

	private Series occurrenceOf(long seriesId, LocalDate occurrenceDate) {
		return series.findById(seriesId).filter(s -> s.occursOn(occurrenceDate))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
	}

	private Task oneOff(long id) {
		return tasks.findById(id).filter(t -> t.seriesId == null)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
	}

	private ItemDto firstOccurrence(Series s) {
		return OccurrenceExpander.expand(s, List.of(), s.startDate, s.startDate.plusDays(6)).getFirst();
	}

	private static LocalDate requiredDate(TaskInput in) {
		LocalDate d = in.date();
		if (d == null) throw bad("Ngày trống");
		return d;
	}

	/** Các trường tùy chọn, chỉ đổi trường nào có mặt trong body. */
	private void applyFields(Task t, TaskInput in) {
		if (in.has("startTime")) t.startTime = in.startTime();
		if (in.has("endTime")) t.endTime = in.endTime();
		if (in.has("labelId")) t.labelId = checkLabel(in.labelId());
		if (in.has("isDeadline")) t.isDeadline = in.bool("isDeadline");
		if (in.has("remindMinutes")) t.remindMinutes = in.remindMinutes();
		if (in.has("note")) t.note = in.note();
		if (in.has("done")) t.doneAt = in.bool("done") ? clock.instant() : null;
	}

	private void applySeriesFields(Series s, TaskInput in) {
		if (in.has("startTime")) s.startTime = in.startTime();
		if (in.has("endTime")) s.endTime = in.endTime();
		if (in.has("labelId")) s.labelId = checkLabel(in.labelId());
		if (in.has("remindMinutes")) s.remindMinutes = in.remindMinutes();
		if (in.has("note")) s.note = in.note();
	}

	private Long checkLabel(Long labelId) {
		if (labelId != null && !labels.existsById(labelId)) throw bad("Nhãn không tồn tại");
		return labelId;
	}

	private static void validate(LocalTime start, LocalTime end) {
		if (end != null && start == null) throw bad("Có giờ kết thúc thì phải có giờ bắt đầu");
		if (end != null && !end.isAfter(start)) throw bad("Giờ kết thúc phải sau giờ bắt đầu");
	}
}
