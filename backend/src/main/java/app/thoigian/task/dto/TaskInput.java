package app.thoigian.task.dto;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Body JSON của POST/PATCH. Giữ dạng Map để phân biệt "không gửi trường" với "gửi null"
 * (PATCH {"labelId": null} là bỏ nhãn). Mọi lỗi kiểu dữ liệu thành 400.
 */
public record TaskInput(Map<String, Object> raw) {
	static final Set<Integer> REMIND_OPTIONS = Set.of(15, 30, 60, 120);

	public boolean has(String field) { return raw.containsKey(field); }

	public String title() {
		Object v = raw.get("title");
		if (!(v instanceof String s) || s.isBlank()) throw bad("Tên việc trống");
		return s.trim();
	}

	public LocalDate date() { return parse("date", LocalDate::parse); }
	public LocalTime startTime() { return parse("startTime", LocalTime::parse); }
	public LocalTime endTime() { return parse("endTime", LocalTime::parse); }
	public String note() { return parse("note", s -> s.isBlank() ? null : s); }

	public Long labelId() {
		Object v = raw.get("labelId");
		if (v == null) return null;
		if (v instanceof Number n) return n.longValue();
		throw bad("labelId không hợp lệ");
	}

	public Integer remindMinutes() {
		Object v = raw.get("remindMinutes");
		if (v == null) return null;
		if (v instanceof Integer n && REMIND_OPTIONS.contains(n)) return n;
		throw bad("Mức nhắc không hợp lệ");
	}

	public boolean bool(String field) {
		Object v = raw.get(field);
		if (v instanceof Boolean b) return b;
		throw bad(field + " không hợp lệ");
	}

	/** Thứ trong tuần 1 (thứ Hai) … 7 (Chủ nhật), bỏ trùng, xếp tăng dần. */
	public List<Integer> repeatWeekdays() {
		Object v = raw.get("repeatWeekdays");
		if (v == null) return List.of();
		if (!(v instanceof List<?> list)) throw bad("repeatWeekdays không hợp lệ");
		for (Object o : list) if (!(o instanceof Integer d) || d < 1 || d > 7) throw bad("Thứ không hợp lệ");
		return list.stream().map(o -> (Integer) o).distinct().sorted().toList();
	}

	private <T> T parse(String field, java.util.function.Function<String, T> parser) {
		Object v = raw.get(field);
		if (v == null) return null;
		if (!(v instanceof String s)) throw bad(field + " không hợp lệ");
		try {
			return parser.apply(s);
		} catch (RuntimeException e) {
			throw bad(field + " không hợp lệ");
		}
	}

	public static ResponseStatusException bad(String msg) {
		return new ResponseStatusException(HttpStatus.BAD_REQUEST, msg);
	}
}
