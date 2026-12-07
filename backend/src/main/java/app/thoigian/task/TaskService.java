package app.thoigian.task;

import app.thoigian.label.LabelRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;

import static app.thoigian.task.TaskInput.bad;

@Service
public class TaskService {
	static final int DEFAULT_REMIND = 30;

	private final TaskRepository tasks;
	private final LabelRepository labels;
	private final Clock clock;

	public TaskService(TaskRepository tasks, LabelRepository labels, Clock clock) {
		this.tasks = tasks;
		this.labels = labels;
		this.clock = clock;
	}

	LocalDate today() { return LocalDate.now(clock); }

	@Transactional
	public ItemDto create(TaskInput in) {
		Task t = new Task(in.title(), in.has("date") && in.date() != null ? in.date() : today(), clock.instant());
		applyFields(t, in);
		if (t.startTime != null && !in.has("remindMinutes")) t.remindMinutes = DEFAULT_REMIND;
		validate(t);
		return ItemDto.of(tasks.save(t), null);
	}

	@Transactional
	public ItemDto update(long id, TaskInput in) {
		Task t = tasks.findById(id).filter(x -> x.seriesId == null)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (in.has("title")) t.title = in.title();
		if (in.has("date")) {
			if (in.date() == null) throw bad("Ngày trống");
			t.date = in.date();
		}
		applyFields(t, in);
		validate(t);
		return ItemDto.of(t, null);
	}

	@Transactional
	public void delete(long id) {
		Task t = tasks.findById(id).filter(x -> x.seriesId == null)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		tasks.delete(t);
	}

	/** Các trường tùy chọn, chỉ đổi trường nào có mặt trong body. */
	void applyFields(Task t, TaskInput in) {
		if (in.has("startTime")) t.startTime = in.startTime();
		if (in.has("endTime")) t.endTime = in.endTime();
		if (in.has("labelId")) t.labelId = checkLabel(in.labelId());
		if (in.has("isDeadline")) t.isDeadline = in.bool("isDeadline");
		if (in.has("remindMinutes")) t.remindMinutes = in.remindMinutes();
		if (in.has("note")) t.note = in.note();
		if (in.has("done")) t.doneAt = in.bool("done") ? clock.instant() : null;
	}

	Long checkLabel(Long labelId) {
		if (labelId != null && !labels.existsById(labelId)) throw bad("Nhãn không tồn tại");
		return labelId;
	}

	static void validate(Task t) {
		if (t.endTime != null && t.startTime == null) throw bad("Có giờ kết thúc thì phải có giờ bắt đầu");
		if (t.endTime != null && !t.endTime.isAfter(t.startTime)) throw bad("Giờ kết thúc phải sau giờ bắt đầu");
	}
}
