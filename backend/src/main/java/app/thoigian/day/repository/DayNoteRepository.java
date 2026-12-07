package app.thoigian.day.repository;

import app.thoigian.day.entity.DayNote;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;

public interface DayNoteRepository extends JpaRepository<DayNote, LocalDate> {
	default String contentOf(LocalDate date) {
		return findById(date).map(DayNote::content).orElse("");
	}
}
