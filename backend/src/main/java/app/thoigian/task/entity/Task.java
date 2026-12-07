package app.thoigian.task.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Một việc một lần, hoặc một override của buổi lặp (seriesId + occurrenceDate khác null):
 * buổi lặp bị sửa riêng, đánh xong, dời ngày (date ≠ occurrenceDate) hoặc xóa (cancelled).
 */
@Entity
public class Task {
	@Id @GeneratedValue(strategy = GenerationType.IDENTITY)
	public Long id;
	public String title;
	public LocalDate date;
	public LocalTime startTime;
	public LocalTime endTime;
	public Long labelId;
	public boolean isDeadline;
	public Integer remindMinutes;
	public String note;
	public Instant doneAt;
	public Long seriesId;
	public LocalDate occurrenceDate;
	public boolean cancelled;
	public Instant createdAt;

	protected Task() {}

	public Task(String title, LocalDate date, Instant createdAt) {
		this.title = title;
		this.date = date;
		this.createdAt = createdAt;
	}
}
