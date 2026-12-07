package app.thoigian.label;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface LabelRepository extends JpaRepository<Label, Long> {
	List<Label> findAllByOrderBySortOrderAscIdAsc();

	@Query("select coalesce(max(l.sortOrder), 0) from Label l")
	int maxSortOrder();
}
