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

  /** False only for a self sign-up whose email link has not been opened yet (and only while email is switched on). */
  @Column(nullable = false)
  public boolean emailVerified = true;

  /** SHA-256 of the pending email link token, and when it was sent; the link works for 24 hours. */
  @Column(length = 64)
  public String verifyTokenHash;

  public java.time.LocalDateTime verifySentAt;

  /** SHA-256 of a pending "quên mật khẩu" token, and when it was sent; the link works for one hour. */
  @Column(length = 64)
  public String resetTokenHash;

  public java.time.LocalDateTime resetSentAt;
}
