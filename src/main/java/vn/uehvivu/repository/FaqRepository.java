package vn.uehvivu.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.uehvivu.domain.Faq;

public interface FaqRepository extends JpaRepository<Faq, Long> {
  List<Faq> findByPublishedTrueOrderBySortOrderAscIdAsc();

  List<Faq> findAllByOrderBySortOrderAscIdAsc();
}
