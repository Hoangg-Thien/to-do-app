package app.thoigian.task.repository;

import app.thoigian.task.entity.Series;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SeriesRepository extends JpaRepository<Series, Long> {
}
