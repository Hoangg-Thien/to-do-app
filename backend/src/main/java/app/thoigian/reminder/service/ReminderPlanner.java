package app.thoigian.reminder.service;

import app.thoigian.reminder.dto.Notice;
import app.thoigian.task.dto.ItemDto;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Tính các thông báo đến hạn trong khoảng (from, to]. Không đụng DB hay đồng hồ; mọi giờ là giờ Việt Nam. */
@Component
public class ReminderPlanner {
	private static final String[] WEEKDAYS = {"Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ nhật"};

	/**
	 * @param items           việc của các ngày quanh khoảng xét (ít nhất hôm nay và ngày mai, cho nhắc vắt qua nửa đêm)
	 * @param undoneDeadlines deadline chưa xong trong vài ngày tới, để nhắc ở mốc còn 3 ngày và còn 1 ngày
	 */
	public List<Notice> due(LocalDateTime from, LocalDateTime to, List<ItemDto> items, List<ItemDto> undoneDeadlines,
							LocalDate today, LocalTime morningTime) {
		List<Notice> out = new ArrayList<>();
		if (inWindow(today.atTime(morningTime), from, to)) out.add(morningSummary(items, undoneDeadlines, today));
		for (ItemDto i : items) {
			if (i.done() || i.startTime() == null || i.remindMinutes() == null) continue;
			LocalDateTime at = i.date().atTime(LocalTime.parse(i.startTime())).minusMinutes(i.remindMinutes());
			if (inWindow(at, from, to)) {
				out.add(new Notice(key(i), i.startTime() + " " + i.title(), "Còn " + duration(i.remindMinutes()) + " nữa", "/"));
			}
		}
		return out;
	}

	/**
	 * Buổi lặp: seriesId + ngày gốc + ngày thật, không bao giờ dùng taskId (buổi ảo chưa có, có thêm khi tạo override).
	 * Đổi giờ, mức nhắc hay ngày thì ra key mới (nhắc lại); đổi tên, nhãn, ghi chú thì key giữ nguyên.
	 */
	static String key(ItemDto i) {
		return i.seriesId() != null
				? "series:%d:%s:%s:%s:%d".formatted(i.seriesId(), i.occurrenceDate(), i.date(), i.startTime(), i.remindMinutes())
				: "task:%d:%s:%s:%d".formatted(i.taskId(), i.date(), i.startTime(), i.remindMinutes());
	}

	private static Notice morningSummary(List<ItemDto> items, List<ItemDto> deadlines, LocalDate today) {
		List<ItemDto> todays = items.stream().filter(i -> i.date().equals(today) && !i.done()).toList();
		List<ItemDto> timed = todays.stream().filter(i -> i.startTime() != null)
				.sorted(Comparator.comparing(ItemDto::startTime)).toList();
		long untimed = todays.size() - timed.size();

		List<String> lines = new ArrayList<>();
		if (todays.isEmpty()) {
			lines.add("Hôm nay chưa có lịch nào.");
		} else {
			List<String> counts = new ArrayList<>();
			if (!timed.isEmpty()) counts.add(timed.size() + " lịch");
			if (untimed > 0) counts.add(untimed + " việc");
			lines.add(String.join(", ", counts));
			for (ItemDto i : timed) lines.add(i.startTime() + " " + i.title());
		}
		for (ItemDto d : deadlines) {
			long left = ChronoUnit.DAYS.between(today, d.date());
			if (left == 3 || left == 1) lines.add(d.title() + ": còn " + left + " ngày");
		}
		String title = "Hôm nay, " + WEEKDAYS[today.getDayOfWeek().getValue() - 1] + " " + today.getDayOfMonth() + "/" + today.getMonthValue();
		return new Notice("morning:" + today, title, String.join("\n", lines), "/");
	}

	private static String duration(int minutes) {
		return minutes % 60 == 0 ? minutes / 60 + " tiếng" : minutes + " phút";
	}

	private static boolean inWindow(LocalDateTime t, LocalDateTime from, LocalDateTime to) {
		return t.isAfter(from) && !t.isAfter(to);
	}
}
