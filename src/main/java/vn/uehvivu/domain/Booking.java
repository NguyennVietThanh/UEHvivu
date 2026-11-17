package vn.uehvivu.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Table(name = "bookings")
public class Booking {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @Column(nullable = false, unique = true, length = 40)
  public String reference;

  @Column(nullable = false, unique = true, length = 80)
  public String requestKey;

  @Column
  public Long accountId;

  @Column(nullable = false, length = 254)
  public String contactEmail;

  @Column(length = 100)
  public String guestAccessHash;

  /** Plain guest code exists only during checkout and is never persisted. */
  @Transient
  public String guestAccessCode;

  @Column(nullable = false)
  public Long offerId;

  @Column(nullable = false, length = 140)
  public String offerTitle;

  @Column(nullable = false)
  public LocalDate startDate;

  @Column(nullable = false)
  public int guests;

  @Column(nullable = false)
  public int rooms;

  @Column(nullable = false)
  public int nights;

  @Column(nullable = false, length = 100)
  public String contactName;

  @Column(nullable = false, length = 25)
  public String phone;

  @Column(nullable = false, precision = 19, scale = 2)
  public BigDecimal total;

  @Column(nullable = false, length = 30)
  public String status;

  @Column(nullable = false, length = 30)
  public String paymentStatus;

  @Column(nullable = false)
  public LocalDateTime createdAt;

  @Column(nullable = false)
  public LocalDateTime expiresAt;

  @Column(nullable = false, length = 600)
  public String policySnapshot;

  @Column(nullable = false, length = 600)
  public String priceSnapshot;
}
