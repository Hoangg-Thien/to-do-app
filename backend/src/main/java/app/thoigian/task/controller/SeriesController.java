package app.thoigian.task.controller;

import app.thoigian.task.dto.ItemDto;
import app.thoigian.task.dto.TaskInput;
import app.thoigian.task.service.TaskService;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

/** Sửa / xóa một buổi lặp, xác định bằng (seriesId, ngày gốc occurrenceDate). */
@RestController
@RequestMapping("/api/series/{seriesId}/occurrences/{occurrenceDate}")
public class SeriesController {
	private final TaskService service;

	public SeriesController(TaskService service) { this.service = service; }

	@PatchMapping
	ItemDto edit(@PathVariable long seriesId,
				 @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate occurrenceDate,
				 @RequestParam TaskService.Scope scope, @RequestBody Map<String, Object> body) {
		return service.editOccurrence(seriesId, occurrenceDate, scope, new TaskInput(body));
	}

	@DeleteMapping
	ResponseEntity<Void> delete(@PathVariable long seriesId,
								@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate occurrenceDate,
								@RequestParam TaskService.Scope scope) {
		service.deleteOccurrence(seriesId, occurrenceDate, scope);
		return ResponseEntity.noContent().build();
	}
}
