package app.thoigian.day.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

import java.time.LocalDate;

/** Ghi chú chung của một ngày. */
@Entity
public class DayNote {
	@Id
	LocalDate date;
	String content;

	protected DayNote() {}

	public DayNote(LocalDate date, String content) {
		this.date = date;
		this.content = content;
	}

	public String content() { return content; }
}
