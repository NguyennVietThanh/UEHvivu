package vn.uehvivu.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Table(name = "payments")
public class Payment {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @Column(nullable = false, unique = true, length = 80)
  public String eventKey;

  @Column(nullable = false)
  public Long bookingId;

  @Column(nullable = false, precision = 19, scale = 2)
  public BigDecimal amount;

  @Column(nullable = false, length = 30)
  public String status;

  @Column(nullable = false, length = 30)
  public String method;

  @Column(nullable = false)
  public LocalDateTime createdAt;
}
