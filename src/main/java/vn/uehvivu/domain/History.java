package vn.uehvivu.domain;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name = "booking_history")
public class History {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @Column(nullable = false)
  public Long bookingId;

  @Column(nullable = false, length = 160)
  public String actor;

  @Column(nullable = false, length = 500)
  public String message;

  @Column(nullable = false)
  public LocalDateTime createdAt;
}
