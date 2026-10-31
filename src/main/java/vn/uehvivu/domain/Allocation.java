package vn.uehvivu.domain;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name = "allocations")
public class Allocation {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @Column(nullable = false)
  public Long bookingId;

  @Column(nullable = false)
  public Long stockId;

  @Column(nullable = false)
  public int quantity;

  @Column(nullable = false)
  public boolean released;
}
