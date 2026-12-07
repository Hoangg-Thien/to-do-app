package app.thoigian.settings.repository;

import app.thoigian.settings.entity.AppSettings;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppSettingsRepository extends JpaRepository<AppSettings, Integer> {
	/** Dòng cài đặt duy nhất, được tạo sẵn trong V1__init.sql. */
	default AppSettings get() {
		return findById(1).orElseThrow();
	}
}
