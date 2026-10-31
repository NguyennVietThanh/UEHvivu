package vn.uehvivu.repository;

import java.time.*;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import vn.uehvivu.domain.Payment;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
  Optional<Payment> findByEventKey(String eventKey);

  List<Payment> findByBookingIdOrderByIdAsc(Long id);
}
