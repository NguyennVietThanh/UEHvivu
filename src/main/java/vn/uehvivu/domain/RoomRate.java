package vn.uehvivu.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Price per room for one night of a room resource; overrides its default nightly price. */
@Entity
@Table(
    name = "room_rates",
    uniqueConstraints = @UniqueConstraint(columnNames = {"resource_id", "rate_date"}))
public class RoomRate {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @Column(nullable = false)
  public Long resourceId;

  @Column(nullable = false)
  public LocalDate rateDate;

  @Column(nullable = false, precision = 19, scale = 2)
  public BigDecimal price;
}
