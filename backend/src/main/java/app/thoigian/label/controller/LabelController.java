package app.thoigian.label.controller;

import app.thoigian.label.entity.Label;
import app.thoigian.label.repository.LabelRepository;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/labels")
public class LabelController {
	private static final Pattern COLOR = Pattern.compile("^#[0-9A-Fa-f]{6}$");
	private final LabelRepository labels;

	public LabelController(LabelRepository labels) { this.labels = labels; }

	record LabelInput(String name, String color) {}

	@GetMapping
	List<Label> list() { return labels.findAllByOrderBySortOrderAscIdAsc(); }

	@PostMapping
	@Transactional
	Label create(@RequestBody LabelInput in) {
		return labels.save(new Label(checkName(in.name()), checkColor(in.color()), labels.maxSortOrder() + 1));
	}

	@PatchMapping("/{id}")
	@Transactional
	Label update(@PathVariable long id, @RequestBody LabelInput in) {
		Label l = labels.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (in.name() != null) l.setName(checkName(in.name()));
		if (in.color() != null) l.setColor(checkColor(in.color()));
		return l;
	}

	/** Việc đang gắn nhãn này còn nguyên, label_id thành null (ON DELETE SET NULL). */
	@DeleteMapping("/{id}")
	ResponseEntity<Void> delete(@PathVariable long id) {
		labels.deleteById(id);
		return ResponseEntity.noContent().build();
	}

	private static String checkName(String name) {
		if (name == null || name.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tên nhãn trống");
		return name.trim();
	}

	private static String checkColor(String color) {
		if (color == null || !COLOR.matcher(color).matches()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Màu không hợp lệ");
		return color.toUpperCase();
	}
}
