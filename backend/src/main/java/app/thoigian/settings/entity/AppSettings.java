package app.thoigian.settings.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

import java.time.LocalTime;

/** Cài đặt chung, chỉ có một dòng (id = 1). */
@Entity
public class AppSettings {
	@Id
	private Integer id;
	private LocalTime morningTime;

	protected AppSettings() {}

	public LocalTime morningTime() { return morningTime; }

	public void setMorningTime(LocalTime morningTime) { this.morningTime = morningTime; }
}
