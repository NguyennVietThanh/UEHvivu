package vn.uehvivu.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.*;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import org.springframework.core.task.TaskExecutor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * A new customer confirms their email by opening a link sent at sign-up; until then they cannot sign in.
 * Only the SHA-256 of the link token is stored, the link lasts 24 hours, and a new one can be asked for once a minute.
 * With email switched off nothing is required, so nobody is locked out.
 */
@Service
public class EmailVerification {
  static final Duration VALID_FOR = Duration.ofHours(24);
  static final Duration RESEND_AFTER = Duration.ofMinutes(1);

  private final SecureRandom random = new SecureRandom();
  private final JdbcTemplate db;
  private final Mailer mailer;
  private final TaskExecutor background;

  public EmailVerification(
      JdbcTemplate db, Mailer mailer,
      @org.springframework.beans.factory.annotation.Qualifier("applicationTaskExecutor") TaskExecutor background) {
    this.db = db;
    this.mailer = mailer;
    this.background = background;
  }

  /** Whether a new sign-up has to confirm its email (only when email can actually be sent). */
  public boolean required() {
    return mailer.enabled();
  }

  static String hash(String token) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
    } catch (java.security.NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  private static LocalDateTime now() {
    return LocalDateTime.now(ZoneOffset.UTC);
  }

  /** Marks the account unconfirmed and emails it a fresh link; baseUrl is the site address the customer used. */
  public void start(String email, String baseUrl) {
    var bytes = new byte[32];
    random.nextBytes(bytes);
    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    var rows = db.queryForList("SELECT full_name FROM accounts WHERE email=?", String.class, email);
    if (rows.isEmpty()) return;
    db.update("UPDATE accounts SET email_verified=?, verify_token_hash=?, verify_sent_at=? WHERE email=?", false, hash(token), now(), email);
    String site = mailer.siteUrl().isEmpty() ? baseUrl.replaceAll("/+$", "") : mailer.siteUrl();
    String link = site + "/verify-email?token=" + token;
    String text = "Xin chào " + rows.getFirst() + ",\n\n"
        + "Cảm ơn bạn đã đăng ký tài khoản UEHvivu. Mở liên kết dưới đây để xác nhận email và bắt đầu đăng nhập:\n\n"
        + link + "\n\nLiên kết có hiệu lực trong 24 giờ. Nếu bạn không đăng ký, hãy bỏ qua email này.\nUEHvivu";
    // SMTP can take seconds; the page should not wait for it.
    background.execute(() -> mailer.send(email, "UEHvivu: xác nhận email đăng ký", text));
  }

  /** Confirms the account whose unexpired link this is; false for an unknown, used or expired link. */
  public boolean confirm(String token) {
    if (token == null || token.isBlank() || token.length() > 100) return false;
    return db.update(
            "UPDATE accounts SET email_verified=?, verify_token_hash=NULL WHERE verify_token_hash=? AND verify_sent_at>?",
            true, hash(token), now().minus(VALID_FOR))
        == 1;
  }

  /** Sends a new link to an unconfirmed account, at most once a minute; says nothing about whether the email exists. */
  public void resend(String email, String baseUrl) {
    if (!required() || email == null) return;
    String mail = email.trim().toLowerCase(Locale.ROOT);
    Integer due = db.queryForObject(
        "SELECT COUNT(*) FROM accounts WHERE email=? AND email_verified=? AND (verify_sent_at IS NULL OR verify_sent_at<?)",
        Integer.class, mail, false, now().minus(RESEND_AFTER));
    if (due != null && due > 0) start(mail, baseUrl);
  }
}
