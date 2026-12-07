package app.thoigian.task.repository;

import app.thoigian.task.entity.Task;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TaskRepository extends JpaRepository<Task, Long> {
	List<Task> findBySeriesIdIsNullAndDateBetweenOrderByCreatedAtAscIdAsc(LocalDate from, LocalDate to);

	/** Việc một lần (kể cả deadline) chưa xong của các ngày trước. Buổi lặp không tính. */
	@Query("select t from Task t where t.seriesId is null and t.doneAt is null and t.date < :today order by t.date, t.createdAt, t.id")
	List<Task> overdue(LocalDate today);

	@Query("select t from Task t where t.seriesId is null and t.isDeadline = true and t.doneAt is null"
			+ " and t.date between :from and :to order by t.date, t.createdAt, t.id")
	List<Task> openDeadlinesBetween(LocalDate from, LocalDate to);

	Optional<Task> findBySeriesIdAndOccurrenceDate(Long seriesId, LocalDate occurrenceDate);

	@Query("select t from Task t where t.seriesId is not null"
			+ " and (t.occurrenceDate between :from and :to or t.date between :from and :to)")
	List<Task> overridesBetween(LocalDate from, LocalDate to);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from Task t where t.seriesId = :seriesId and t.occurrenceDate >= :from")
	void deleteOverridesFrom(Long seriesId, LocalDate from);
}
