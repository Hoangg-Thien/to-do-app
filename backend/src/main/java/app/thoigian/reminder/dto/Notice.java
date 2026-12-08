package app.thoigian.reminder.dto;

/** Một thông báo sắp gửi. key dùng để chống gửi trùng (bảng sent_notification). */
public record Notice(String key, String title, String body, String url) {}
