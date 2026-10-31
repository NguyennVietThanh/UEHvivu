package vn.uehvivu.repository;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.uehvivu.domain.RoomRate;

public interface RoomRateRepository extends JpaRepository<RoomRate, Long> {
  List<RoomRate> findByResourceIdAndRateDateBetweenOrderByRateDateAsc(
      Long resourceId, LocalDate from, LocalDate to);

  org.springframework.data.domain.Page<RoomRate> findByResourceIdAndRateDateBetween(
      Long resourceId,
      LocalDate from,
      LocalDate to,
      org.springframework.data.domain.Pageable pageable);
}
