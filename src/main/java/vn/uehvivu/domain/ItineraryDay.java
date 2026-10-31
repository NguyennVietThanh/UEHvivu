package vn.uehvivu.domain;

import jakarta.persistence.*;

/** One day of an offer's programme, shown as "Ngày 1, Ngày 2..." on the detail page. */
@Entity
@Table(name = "itinerary_days")
public class ItineraryDay {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @Column(nullable = false)
  public Long offerId;

  @Column(nullable = false)
  public int dayNo;

  @Column(nullable = false, length = 160)
  public String title;

  /** Meals included that day, for example "Sáng, trưa, tối". */
  @Column(nullable = false, length = 60)
  public String meals;

  @Column(nullable = false, length = 2000)
  public String body;
}
