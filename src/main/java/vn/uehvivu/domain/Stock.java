package vn.uehvivu.domain;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(
    name = "stocks",
    uniqueConstraints = @UniqueConstraint(columnNames = {"resource_id", "service_date"}))
public class Stock {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @Column(nullable = false)
  public Long resourceId;

  @Column(nullable = false)
  public LocalDate serviceDate;

  @Column(nullable = false)
  public int capacity;

  @Column(nullable = false)
  public int reserved;
}
