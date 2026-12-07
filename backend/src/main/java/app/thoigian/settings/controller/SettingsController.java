package app.thoigian.settings.controller;

import app.thoigian.settings.entity.AppSettings;
import app.thoigian.settings.repository.AppSettingsRepository;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

@RestController
@RequestMapping("/api/settings")
public class SettingsController {
	private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");
	private final AppSettingsRepository settings;

	public SettingsController(AppSettingsRepository settings) { this.settings = settings; }

	public record SettingsDto(String morningTime) {
		static SettingsDto of(AppSettings s) { return new SettingsDto(s.morningTime().format(HHMM)); }
	}

	@GetMapping
	SettingsDto get() { return SettingsDto.of(settings.get()); }

	@PutMapping
	@Transactional
	SettingsDto put(@RequestBody SettingsDto in) {
		AppSettings s = settings.get();
		s.setMorningTime(parse(in.morningTime()));
		return SettingsDto.of(s);
	}

	private static LocalTime parse(String hhmm) {
		try {
			return LocalTime.parse(hhmm, HHMM);
		} catch (DateTimeParseException | NullPointerException e) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Giờ phải có dạng HH:mm");
		}
	}
}
