package vn.uehvivu.repository;

import jakarta.persistence.LockModeType;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import vn.uehvivu.domain.Booking;

public interface BookingRepository extends JpaRepository<Booking, Long> {
  List<Booking> findByAccountIdOrderByCreatedAtDesc(Long id);

  Page<Booking> findByAccountId(Long accountId, Pageable pageable);

  Optional<Booking> findByRequestKey(String key);

  Optional<Booking> findByReferenceIgnoreCase(String reference);

  List<Booking> findByStatusAndExpiresAtBefore(String status, LocalDateTime now);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select b from Booking b where b.id=:id")
  Optional<Booking> lock(@Param("id") Long id);

  // locate() matches text literally (no LIKE wildcards); text must already be lower-case.
  // "No text filter" is '' rather than null: SQL Server rejects a null bound without a type
  // inside CHARINDEX (nvarchar vs varbinary).
  @Query(
      """
      select b from Booking b
      where (:text = ''
             or locate(:text, lower(b.reference)) > 0
             or locate(:text, lower(b.contactName)) > 0
             or locate(:text, lower(b.contactEmail)) > 0
             or locate(:text, b.phone) > 0
             or b.accountId in (select a.id from Account a where locate(:text, lower(a.email)) > 0))
        and (:status is null or b.status = :status)
        and (:payment is null or b.paymentStatus = :payment)
        and (:from is null or b.startDate >= :from)
        and (:to is null or b.startDate <= :to)
        and (:samples = true or b.requestKey not like 'sample-%')
      """)
  Page<Booking> search(
      @Param("text") String text,
      @Param("status") String status,
      @Param("payment") String payment,
      @Param("from") LocalDate from,
      @Param("to") LocalDate to,
      @Param("samples") boolean samples,
      Pageable pageable);
}
