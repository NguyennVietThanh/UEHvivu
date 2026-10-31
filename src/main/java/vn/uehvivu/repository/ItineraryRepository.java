package vn.uehvivu.repository;

import java.util.*;
import org.springframework.data.jpa.repository.*;
import vn.uehvivu.domain.ItineraryDay;

public interface ItineraryRepository extends JpaRepository<ItineraryDay, Long> {
  List<ItineraryDay> findByOfferIdOrderByDayNoAsc(Long offerId);
  void deleteByOfferId(Long offerId);
}
