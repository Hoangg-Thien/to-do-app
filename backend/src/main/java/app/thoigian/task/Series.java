package app.thoigian.task;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;

/** Lịch lặp hằng tuần. Các buổi không lưu sẵn mà được tính ra bởi OccurrenceExpander. */
@Entity
public class Series {
	@Id @GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;
	String title;
	/** 1 = thứ Hai … 7 = Chủ nhật, xếp tăng dần. */
	Integer[] weekdays;
	LocalDate startDate;
	LocalDate endDate;
	LocalTime startTime;
	LocalTime endTime;
	Long labelId;
	Integer remindMinutes;
	String note;

	protected Series() {}

	Series(String title, Integer[] weekdays, LocalDate startDate) {
		this.title = title;
		this.weekdays = weekdays;
		this.startDate = startDate;
	}

	List<Integer> weekdayList() { return Arrays.asList(weekdays); }

	boolean occursOn(LocalDate d) {
		return !d.isBefore(startDate) && (endDate == null || !d.isAfter(endDate))
				&& weekdayList().contains(d.getDayOfWeek().getValue());
	}

	/** Bản sao cho "Từ giờ về sau": chuỗi mới bắt đầu từ ngày from. */
	Series copyFrom(LocalDate from) {
		Series s = new Series(title, weekdays, from);
		s.endDate = endDate;
		s.startTime = startTime;
		s.endTime = endTime;
		s.labelId = labelId;
		s.remindMinutes = remindMinutes;
		s.note = note;
		return s;
	}
}
