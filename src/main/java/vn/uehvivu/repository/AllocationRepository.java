package vn.uehvivu.repository;

import java.time.*;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import vn.uehvivu.domain.Allocation;

public interface AllocationRepository extends JpaRepository<Allocation, Long> {
  List<Allocation> findByBookingIdOrderByStockIdAsc(Long id);
}
