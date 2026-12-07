package app.thoigian.day.controller;

import app.thoigian.day.dto.DayDtos.Day;
import app.thoigian.day.dto.DayDtos.Today;
import app.thoigian.day.dto.DayDtos.Week;
import app.thoigian.day.entity.DayNote;
import app.thoigian.day.repository.DayNoteRepository;
import app.thoigian.day.service.DayService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

@RestController
@RequestMapping("/api")
public class DayController {
	private final DayService days;
	private final DayNoteRepository notes;

	public DayController(DayService days, DayNoteRepository notes) {
		this.days = days;
		this.notes = notes;
	}

	record NoteInput(String content) {}

	@GetMapping("/today")
	Today today() { return days.today(); }

	@GetMapping("/days/{date}")
	Day day(@PathVariable @DateTimeFormat(iso = ISO.DATE) LocalDate date) { return days.day(date); }

	@GetMapping("/week")
	Week week(@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate start) { return days.week(start); }

	@PutMapping("/days/{date}/note")
	ResponseEntity<Void> putNote(@PathVariable @DateTimeFormat(iso = ISO.DATE) LocalDate date, @RequestBody NoteInput in) {
		if (in.content() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		notes.save(new DayNote(date, in.content()));
		return ResponseEntity.noContent().build();
	}
}
