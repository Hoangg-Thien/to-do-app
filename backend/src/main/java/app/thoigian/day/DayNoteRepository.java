package app.thoigian.day;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;

public interface DayNoteRepository extends JpaRepository<DayNote, LocalDate> {
	default String contentOf(LocalDate date) {
		return findById(date).map(DayNote::content).orElse("");
	}
}
