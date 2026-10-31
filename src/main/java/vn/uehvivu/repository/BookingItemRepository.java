package vn.uehvivu.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.uehvivu.domain.BookingItem;

public interface BookingItemRepository extends JpaRepository<BookingItem, Long> {
  List<BookingItem> findByBookingIdOrderByIdAsc(Long bookingId);
}
