package app.thoigian.reminder.job;

import app.thoigian.ThoiGianApplication;
import app.thoigian.push.service.PushSender;
import app.thoigian.reminder.dto.Notice;
import app.thoigian.reminder.entity.SentNotification;
import app.thoigian.reminder.repository.SentNotificationRepository;
import app.thoigian.reminder.service.ReminderPlanner;
import app.thoigian.settings.repository.AppSettingsRepository;
import app.thoigian.task.dto.ItemDto;
import app.thoigian.task.service.TaskService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Mỗi phút: gửi các nhắc đến hạn trong 15 phút vừa qua mà chưa gửi (server tắt dưới 15 phút vẫn không sót). */
@Component
public class ReminderJob {
	static final Duration LATE_LIMIT = Duration.ofMinutes(15);

	private final TaskService tasks;
	private final AppSettingsRepository settings;
	private final ReminderPlanner planner;
	private final PushSender sender;
	private final SentNotificationRepository sent;
	private final Clock clock;

	public ReminderJob(TaskService tasks, AppSettingsRepository settings, ReminderPlanner planner, PushSender sender,
					   SentNotificationRepository sent, Clock clock) {
		this.tasks = tasks;
		this.settings = settings;
		this.planner = planner;
		this.sender = sender;
		this.sent = sent;
		this.clock = clock;
	}

	@Scheduled(cron = "0 * * * * *", zone = "Asia/Ho_Chi_Minh")
	public void run() {
		// Máy chủ chạy UTC: luôn quy về giờ Việt Nam
		LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), ThoiGianApplication.VN);
		LocalDateTime from = now.minus(LATE_LIMIT);
		LocalDate today = now.toLocalDate();
		List<ItemDto> items = tasks.itemsBetween(from.toLocalDate(), today.plusDays(1));
		List<ItemDto> deadlines = tasks.openDeadlinesBetween(today, today.plusDays(3));
		for (Notice n : planner.due(from, now, items, deadlines, today, settings.get().morningTime())) {
			if (sent.existsById(n.key())) continue;
			// Chỉ ghi "đã gửi" khi ít nhất một máy nhận; lỗi thì phút sau thử lại
			if (sender.sendToAll(n) > 0) sent.save(new SentNotification(n.key(), clock.instant()));
		}
	}
}
