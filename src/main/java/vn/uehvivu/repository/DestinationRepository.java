package vn.uehvivu.repository;

import java.util.*;
import org.springframework.data.jpa.repository.*;
import vn.uehvivu.domain.Destination;

public interface DestinationRepository extends JpaRepository<Destination, String> {
  List<Destination> findAllByOrderBySortOrderAsc();
}
