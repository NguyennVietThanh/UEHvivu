package vn.uehvivu.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "faqs")
public class Faq {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @Column(nullable = false, length = 300)
  public String question;

  @Column(nullable = false, length = 2000)
  public String answer;

  @Column(nullable = false)
  public int sortOrder;

  @Column(nullable = false)
  public boolean published;
}
