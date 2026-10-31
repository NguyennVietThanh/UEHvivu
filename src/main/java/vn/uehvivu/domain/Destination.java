package vn.uehvivu.domain;

import jakarta.persistence.*;

/** A place offers belong to; region groups places for menus, tabs and filters. */
@Entity
@Table(name = "destinations")
public class Destination {
  @Id
  @Column(length = 30)
  public String code;

  @Column(nullable = false, length = 60)
  public String name;

  /** mien-bac, mien-trung, tay-nguyen, dong-nam-bo or tay-nam-bo. */
  @Column(nullable = false, length = 20)
  public String region;

  @Column(nullable = false, length = 160)
  public String tagline;

  /** Cover photo: /images/{imageKey}.jpg. */
  @Column(nullable = false, length = 20)
  public String imageKey;

  @Column(nullable = false)
  public int sortOrder;
}
