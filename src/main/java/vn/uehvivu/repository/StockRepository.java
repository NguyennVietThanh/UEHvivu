package vn.uehvivu.repository;

import jakarta.persistence.LockModeType;
import java.time.*;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import vn.uehvivu.domain.Stock;

public interface StockRepository extends JpaRepository<Stock, Long> {
  Optional<Stock> findByResourceIdAndServiceDate(Long resourceId, LocalDate date);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select s from Stock s where s.id=:id")
  Optional<Stock> lock(@Param("id") Long id);

  List<Stock> findByServiceDateBetweenOrderByServiceDateAsc(LocalDate from, LocalDate to);

  List<Stock> findByResourceIdInAndServiceDateBetween(
      Collection<Long> resourceIds, LocalDate from, LocalDate to);
}
