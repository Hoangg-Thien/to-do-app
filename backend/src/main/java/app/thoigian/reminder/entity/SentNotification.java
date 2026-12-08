package app.thoigian.reminder.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

import java.time.Instant;

/** Thông báo đã gửi thành công, theo key, để không gửi lại (kể cả sau khi server khởi động lại). */
@Entity
public class SentNotification {
	@Id
	private String key;
	private Instant sentAt;

	protected SentNotification() {}

	public SentNotification(String key, Instant sentAt) {
		this.key = key;
		this.sentAt = sentAt;
	}
}
