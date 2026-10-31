package vn.uehvivu.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Table(name = "resources")
public class Resource {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @Column(nullable = false, length = 140)
  public String name;

  @Column(nullable = false, length = 20)
  public String kind;

  @Column(nullable = false, length = 30)
  public String destination;

  @Column(nullable = false)
  public int capacityPerUnit;

  @Column(nullable = false, precision = 19, scale = 2)
  public BigDecimal nightlyPrice;
}
