package vn.uehvivu.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.uehvivu.domain.BookingTraveler;

public interface BookingTravelerRepository extends JpaRepository<BookingTraveler, Long> {
  List<BookingTraveler> findByBookingIdOrderByIdAsc(Long bookingId);
}
