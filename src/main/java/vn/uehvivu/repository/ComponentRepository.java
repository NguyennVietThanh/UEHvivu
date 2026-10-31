package vn.uehvivu.repository;

import java.time.*;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import vn.uehvivu.domain.Component;

public interface ComponentRepository extends JpaRepository<Component, Long> {
  List<Component> findByOfferIdOrderByIdAsc(Long offerId);

  List<Component> findByOfferIdIn(Collection<Long> offerIds);

  void deleteByOfferId(Long offerId);
}
