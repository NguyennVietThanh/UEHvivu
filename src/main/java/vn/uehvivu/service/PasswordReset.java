package vn.uehvivu.service;

import java.security.SecureRandom;
import java.time.*;
import java.util.Base64;
import java.util.Locale;
import org.springframework.core.task.TaskExecutor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * "Quên mật khẩu": an emailed link, valid one hour and usable once, lets the owner of the email choose a new password.
 * Asking never reveals whether the email has an account; a new link can be asked for once a minute.
 */
@Service
public class PasswordReset {
  static final Duration VALID_FOR = Duration.ofHours(1);
  static final Duration RESEND_AFTER = Duration.ofMinutes(1);

  private final SecureRandom random = new SecureRandom();
  private final JdbcTemplate db;
  private final Mailer mailer;
  private final PasswordEncoder encoder;
  private final SignedInSessions sessions;
  private final TaskExecutor background;

  public PasswordReset(
      JdbcTemplate db, Mailer mailer, PasswordEncoder encoder, SignedInSessions sessions,
      @org.springframework.beans.factory.annotation.Qualifier("applicationTaskExecutor") TaskExecutor background) {
    this.db = db;
    this.mailer = mailer;
    this.encoder = encoder;
    this.sessions = sessions;
    this.background = background;
  }

  /** Without email there is no safe way to prove who is asking, so the page sends people to support instead. */
  public boolean available() {
    return mailer.enabled();
  }

  private static LocalDateTime now() {
    return LocalDateTime.now(ZoneOffset.UTC);
  }

  /** Emails a reset link if the email has an account and none was sent in the last minute; otherwise does nothing. */
  public void request(String email, String baseUrl) {
    if (!available() || email == null) return;
    String mail = email.trim().toLowerCase(Locale.ROOT);
    if (mail.length() > 160) return;
    var names = db.queryForList(
        "SELECT full_name FROM accounts WHERE email=? AND (reset_sent_at IS NULL OR reset_sent_at<?)",
        String.class, mail, now().minus(RESEND_AFTER));
    if (names.isEmpty()) return;
    var bytes = new byte[32];
    random.nextBytes(bytes);
    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    db.update("UPDATE accounts SET reset_token_hash=?, reset_sent_at=? WHERE email=?", EmailVerification.hash(token), now(), mail);
    String site = mailer.siteUrl().isEmpty() ? baseUrl.replaceAll("/+$", "") : mailer.siteUrl();
    String text = "Xin chào " + names.getFirst() + ",\n\n"
        + "Chúng tôi nhận được yêu cầu đặt lại mật khẩu cho tài khoản UEHvivu của bạn. Mở liên kết dưới đây để chọn mật khẩu mới:\n\n"
        + site + "/reset-password?token=" + token
        + "\n\nLiên kết có hiệu lực trong 1 giờ và chỉ dùng được một lần. Nếu bạn không yêu cầu, hãy bỏ qua email này; mật khẩu hiện tại vẫn giữ nguyên.\nUEHvivu";
    background.execute(() -> mailer.send(mail, "UEHvivu: đặt lại mật khẩu", text));
  }

  /** Whether the link can still be used (for showing the form). */
  public boolean valid(String token) {
    if (token == null || token.isBlank() || token.length() > 100) return false;
    Integer n = db.queryForObject("SELECT COUNT(*) FROM accounts WHERE reset_token_hash=? AND reset_sent_at>?",
        Integer.class, EmailVerification.hash(token), now().minus(VALID_FOR));
    return n != null && n == 1;
  }

  /**
   * Sets the new password and uses up the link. Opening the link also proves the email, so an unconfirmed sign-up
   * becomes confirmed. Every signed-in session of the account ends.
   */
  public void complete(String token, String password, String confirm) {
    if (!AccountService.validPassword(password)) throw new Problem(400, "Mật khẩu từ 10 đến 72 ký tự.");
    if (!password.equals(confirm)) throw new Problem(400, "Hai lần nhập mật khẩu không khớp.");
    if (!valid(token)) throw new Problem(410, "Liên kết đặt lại mật khẩu không đúng hoặc đã hết hạn.");
    String hash = EmailVerification.hash(token);
    var emails = db.queryForList("SELECT email FROM accounts WHERE reset_token_hash=?", String.class, hash);
    int changed = db.update(
        "UPDATE accounts SET password=?, reset_token_hash=NULL, reset_sent_at=NULL, email_verified=?, verify_token_hash=NULL"
            + " WHERE reset_token_hash=? AND reset_sent_at>?",
        encoder.encode(password), true, hash, now().minus(VALID_FOR));
    if (changed != 1) throw new Problem(410, "Liên kết đặt lại mật khẩu không đúng hoặc đã hết hạn.");
    emails.forEach(sessions::endAll);
  }
}
