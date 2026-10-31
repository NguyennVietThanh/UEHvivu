package vn.uehvivu.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "booking_items")
public class BookingItem {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @Column(nullable = false)
  public Long bookingId;

  @Column(nullable = false)
  public Long offerId;

  @Column(nullable = false, length = 140)
  public String title;

  @Column(nullable = false)
  public LocalDate startDate;

  /** Check-out day for rooms (not a night of the stay); equals startDate for day services. */
  @Column(nullable = false)
  public LocalDate endDate;

  /** People taking a seat or bed: adults plus children. */
  @Column(nullable = false)
  public int guests;

  /** Children aged 2–11, included in guests. */
  @Column(nullable = false)
  public int children;

  /** Infants under 2, not included in guests. */
  @Column(nullable = false)
  public int infants;

  @Column(nullable = false)
  public int rooms;

  @Column(nullable = false)
  public int nights;

  @Column(nullable = false, precision = 19, scale = 2)
  public BigDecimal total;

  @Column(nullable = false, length = 600)
  public String priceSnapshot;
}
