package app.thoigian.task.controller;

import app.thoigian.task.dto.ItemDto;
import app.thoigian.task.dto.TaskInput;
import app.thoigian.task.service.TaskService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {
	private final TaskService service;

	public TaskController(TaskService service) { this.service = service; }

	@PostMapping
	ItemDto create(@RequestBody Map<String, Object> body) { return service.create(new TaskInput(body)); }

	@PatchMapping("/{id}")
	ItemDto update(@PathVariable long id, @RequestBody Map<String, Object> body) {
		return service.update(id, new TaskInput(body));
	}

	@DeleteMapping("/{id}")
	ResponseEntity<Void> delete(@PathVariable long id) {
		service.delete(id);
		return ResponseEntity.noContent().build();
	}
}
