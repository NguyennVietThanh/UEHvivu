package vn.uehvivu.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Table(name = "offers")
public class Offer {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @Column(nullable = false, length = 140)
  public String title;

  @Column(nullable = false, length = 20)
  public String kind;

  @Column(nullable = false, length = 30)
  public String destination;

  @Column(nullable = false, length = 3000)
  public String description;

  @Column(nullable = false, length = 160)
  public String subtitle;

  @Column(nullable = false, length = 20)
  public String imageKey;

  @Column(nullable = false, precision = 19, scale = 2)
  public BigDecimal price;

  @Column(nullable = false)
  public int nights;

  @Column(nullable = false)
  public int discountPercent;

  @Column(nullable = false)
  public boolean active = true;

  /** Share of the per-guest price paid by a child aged 2–11. */
  @Column(nullable = false)
  public int childPercent = 75;

  /** Share of the per-guest price paid by an infant under 2 (no seat of their own). */
  @Column(nullable = false)
  public int infantPercent = 0;

  /** City the trip starts from, for example "Hà Nội". */
  @Column(nullable = false, length = 60)
  public String departure = "TP. Hồ Chí Minh";

  @Column(nullable = false, length = 40)
  public String transport = "Xe du lịch";

  /** Short card label such as "Giá tốt"; empty for none. */
  @Column(nullable = false, length = 30)
  public String badge = "";

  /** One item per line. */
  @Column(nullable = false, length = 1000)
  public String highlights = "";

  /** "Giá bao gồm", one item per line. */
  @Column(nullable = false, length = 1500)
  public String includes = "";

  /** "Giá không bao gồm", one item per line. */
  @Column(nullable = false, length = 1000)
  public String excludes = "";

  /** Operational details used primarily by independently bookable bus services. */
  @Column(nullable = false, length = 120)
  public String operatorName = "";

  @Column(nullable = false, length = 240)
  public String pickupPoint = "";

  @Column(nullable = false, length = 240)
  public String dropoffPoint = "";

  /** Local wall-clock values in HH:mm format; strings keep JSON, HTML and both databases aligned. */
  @Column(nullable = false, length = 5)
  public String departureTime = "";

  @Column(nullable = false, length = 5)
  public String arrivalTime = "";

  @Column(nullable = false, length = 500)
  public String baggagePolicy = "";
}
