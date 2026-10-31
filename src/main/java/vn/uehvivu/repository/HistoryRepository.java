package vn.uehvivu.repository;

import java.time.*;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import vn.uehvivu.domain.History;

public interface HistoryRepository extends JpaRepository<History, Long> {
  List<History> findByBookingIdOrderByIdAsc(Long id);
}
