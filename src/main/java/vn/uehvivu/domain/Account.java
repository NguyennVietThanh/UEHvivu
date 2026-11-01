package vn.uehvivu.domain;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name = "accounts")
public class Account {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @Column(nullable = false, unique = true, length = 160)
  public String email;

  @Column(nullable = false)
  public String password;

  @Column(nullable = false, length = 100)
  public String fullName;

  @Column(nullable = false, length = 20)
  public String role;

  /** Optional; pre-fills the contact phone when booking. */
  @Column(length = 25)
  public String phone;

  /** Set by staff; a locked account cannot sign in. */
  @Column(nullable = false)
  public boolean locked;
}
