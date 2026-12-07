package app.thoigian.day.controller;

import app.thoigian.day.entity.DayNote;
import app.thoigian.day.repository.DayNoteRepository;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

@RestController
@RequestMapping("/api")
public class DayController {
	private final DayNoteRepository notes;

	public DayController(DayNoteRepository notes) { this.notes = notes; }

	record NoteInput(String content) {}

	@PutMapping("/days/{date}/note")
	ResponseEntity<Void> putNote(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
								 @RequestBody NoteInput in) {
		if (in.content() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		notes.save(new DayNote(date, in.content()));
		return ResponseEntity.noContent().build();
	}
}
