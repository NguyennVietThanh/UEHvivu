package vn.uehvivu.repository;

import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import vn.uehvivu.domain.Offer;

public interface OfferRepository extends JpaRepository<Offer, Long> {
  /**
   * Offers on sale. An empty kind, destination or text means "any"; text must be lower-case and is
   * matched literally (no LIKE wildcards). Empty strings rather than nulls: SQL Server rejects an
   * untyped null inside CHARINDEX.
   */
  @Query(
      """
      select o from Offer o
      where o.active = true
        and (:kind = '' or o.kind = :kind)
        and (:destination = '' or o.destination = :destination)
        and (:text = ''
             or locate(:text, lower(o.title)) > 0
             or locate(:text, lower(o.description)) > 0)
      """)
  Page<Offer> searchActive(
      @Param("kind") String kind,
      @Param("destination") String destination,
      @Param("text") String text,
      Pageable pageable);

  /** The staff catalog: every offer, on sale or not. As in searchActive, '' means any kind or text. */
  @Query(
      """
      select o from Offer o
      where (:kind = '' or o.kind = :kind)
        and (:text = ''
             or locate(:text, lower(o.title)) > 0
             or locate(:text, lower(o.destination)) > 0)
      """)
  Page<Offer> staffSearch(@Param("kind") String kind, @Param("text") String text, Pageable pageable);

  /**
   * The storefront catalog with every filter of the explore page. As in searchActive, an empty
   * string means "any"; dated is non-empty when only offers with a free first-day place between
   * from and to should be returned. Prices are compared before discount: [minPrice, maxPrice).
   */
  @Query(
      """
      select o from Offer o
      where o.active = true
        and (:kind = '' or o.kind = :kind)
        and (:destination = '' or o.destination = :destination)
        and (:region = ''
             or o.destination in (select d.code from Destination d where d.region = :region))
        and (:departure = '' or o.departure = :departure)
        and o.price >= :minPrice and o.price < :maxPrice
        and (:text = ''
             or locate(:text, lower(o.title)) > 0
             or locate(:text, lower(o.description)) > 0)
        and (:dated = ''
             or exists (select c.id from Component c, Stock s
                        where c.offerId = o.id and c.dayOffset = 0 and s.resourceId = c.resourceId
                          and s.serviceDate >= :from and s.serviceDate <= :to
                          and s.reserved < s.capacity))
      """)
  Page<Offer> catalog(
      @Param("kind") String kind,
      @Param("destination") String destination,
      @Param("region") String region,
      @Param("departure") String departure,
      @Param("minPrice") BigDecimal minPrice,
      @Param("maxPrice") BigDecimal maxPrice,
      @Param("text") String text,
      @Param("dated") String dated,
      @Param("from") LocalDate from,
      @Param("to") LocalDate to,
      Pageable pageable);

  @Query("select distinct o.departure from Offer o where o.active = true order by o.departure")
  List<String> activeDepartures();

  boolean existsByDestinationIn(Collection<String> destinations);

  boolean existsByKindAndDestination(String kind, String destination);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select o from Offer o where o.id=:id")
  Optional<Offer> lock(@Param("id") Long id);
}
