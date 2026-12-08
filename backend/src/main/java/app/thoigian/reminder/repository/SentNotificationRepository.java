package app.thoigian.reminder.repository;

import app.thoigian.reminder.entity.SentNotification;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SentNotificationRepository extends JpaRepository<SentNotification, String> {
}
