package vn.uehvivu.domain;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name = "components")
public class Component {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @Column(nullable = false)
  public Long offerId;

  @Column(nullable = false)
  public Long resourceId;

  @Column(nullable = false)
  public int dayOffset;

  @Column(nullable = false)
  public int durationDays;

  @Column(nullable = false, length = 20)
  public String basis;
}
