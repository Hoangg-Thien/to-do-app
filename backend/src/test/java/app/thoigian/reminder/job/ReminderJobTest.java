package app.thoigian.reminder.job;

import app.thoigian.IntegrationTest;
import app.thoigian.push.entity.PushSubscription;
import app.thoigian.push.repository.PushSubscriptionRepository;
import app.thoigian.settings.repository.AppSettingsRepository;
import app.thoigian.task.dto.ItemDto;
import app.thoigian.task.dto.TaskInput;
import app.thoigian.task.service.TaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ReminderJobTest extends IntegrationTest {
	static final String EP = "https://web.push.apple.com/phone";
	@Autowired ReminderJob job;
	@Autowired PushSubscriptionRepository subs;
	@Autowired AppSettingsRepository settings;
	@Autowired TaskService tasks;

	@BeforeEach
	void phoneSubscribed() { subs.save(new PushSubscription(EP, "p", "a")); }

	int sentRows() { return jdbc.queryForObject("select count(*) from sent_notification", Integer.class); }

	List<String> titles() { return push.sent.stream().map(s -> s.payload().replaceAll(".*\"title\":\"([^\"]*)\".*", "$1")).toList(); }

	@Test
	void runsWithVietnamTimeOnUtcClock() {
		clock.set(Instant.parse("2026-12-07T23:30:30Z")); // 06:30:30 ngày 08/12 giờ Việt Nam
		job.run();
		assertThat(titles()).containsExactly("Hôm nay, Thứ Ba 8/12");
	}

	@Test
	void noDuplicateAfterRestart() {
		clock.setVn("2026-12-08T06:30:20");
		job.run();
		clock.setVn("2026-12-08T06:31:20");
		job.run(); // lần chạy sau (hoặc sau khi khởi động lại) đọc sent_notification trong DB
		assertThat(push.sent).hasSize(1);
		assertThat(sentRows()).isEqualTo(1);
	}

	@Test
	void overrideCreatedAfterReminderSentNoResend() {
		ItemDto first = tasks.create(new TaskInput(Map.of("title", "Dạy thêm", "date", "2026-12-08", "startTime", "17:30",
				"remindMinutes", 30, "repeatWeekdays", List.of(2))));
		clock.setVn("2026-12-08T17:00:10");
		job.run();
		assertThat(titles()).containsExactly("17:30 Dạy thêm");

		clock.setVn("2026-12-08T17:05:00");
		tasks.editOccurrence(first.seriesId(), LocalDate.of(2026, 12, 8), TaskService.Scope.THIS, new TaskInput(Map.of("note", "mang sách")));
		clock.setVn("2026-12-08T17:06:00");
		job.run();
		assertThat(push.sent).hasSize(1);
	}

	@Test
	void timedReminderOfOneOffTask() {
		tasks.create(new TaskInput(Map.of("title", "Họp tổ", "date", "2026-12-08", "startTime", "14:00", "remindMinutes", 15)));
		clock.setVn("2026-12-08T13:45:05");
		job.run();
		assertThat(titles()).containsExactly("14:00 Họp tổ");
	}

	@Test
	void morningOncePerDayEvenIfTimeChanged() {
		clock.setVn("2026-12-08T06:30:05");
		job.run();
		settings.save(withMorning(LocalTime.of(6, 40)));
		clock.setVn("2026-12-08T06:40:05");
		job.run();
		assertThat(push.sent).hasSize(1);

		clock.setVn("2026-12-09T06:40:05");
		job.run();
		assertThat(titles()).containsExactly("Hôm nay, Thứ Ba 8/12", "Hôm nay, Thứ Tư 9/12");
	}

	@Test
	void lateUpTo15MinStillSent() {
		clock.setVn("2026-12-08T06:44:00"); // server vừa tắt một lúc
		job.run();
		assertThat(push.sent).hasSize(1);
	}

	@Test
	void lateOver15MinNotSent() {
		clock.setVn("2026-12-08T06:46:00");
		job.run();
		assertThat(push.sent).isEmpty();
	}

	@Test
	void sendFailureDoesNotMarkSent() {
		push.statusByEndpoint.put(EP, 500);
		clock.setVn("2026-12-08T06:30:05");
		job.run();
		assertThat(push.sent).hasSize(1);
		assertThat(sentRows()).isZero();

		push.statusByEndpoint.clear();
		push.errorByEndpoint.put(EP, new IllegalStateException("mất mạng"));
		clock.setVn("2026-12-08T06:31:05");
		job.run();
		assertThat(sentRows()).isZero();

		push.errorByEndpoint.clear(); // phút sau thử lại được
		clock.setVn("2026-12-08T06:32:05");
		job.run();
		assertThat(sentRows()).isEqualTo(1);
	}

	private app.thoigian.settings.entity.AppSettings withMorning(LocalTime t) {
		var s = settings.get();
		s.setMorningTime(t);
		return s;
	}
}
