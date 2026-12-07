package app.thoigian.task;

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
	Long id;
	String title;
	LocalDate date;
	LocalTime startTime;
	LocalTime endTime;
	Long labelId;
	boolean isDeadline;
	Integer remindMinutes;
	String note;
	Instant doneAt;
	Long seriesId;
	LocalDate occurrenceDate;
	boolean cancelled;
	Instant createdAt;

	protected Task() {}

	Task(String title, LocalDate date, Instant createdAt) {
		this.title = title;
		this.date = date;
		this.createdAt = createdAt;
	}
}
