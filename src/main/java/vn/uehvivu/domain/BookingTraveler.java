package vn.uehvivu.domain;

import jakarta.persistence.*;

/** One person travelling under a booking; visible to the booking owner and admins only. */
@Entity
@Table(name = "booking_travelers")
public class BookingTraveler {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @Column(nullable = false)
  public Long bookingId;

  @Column(nullable = false, length = 100)
  public String fullName;

  /** ADULT (12+), CHILD (2–11) or INFANT (under 2). */
  @Column(nullable = false, length = 10)
  public String ageGroup;
}
