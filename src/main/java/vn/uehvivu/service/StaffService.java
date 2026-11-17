package vn.uehvivu.service;

import java.security.SecureRandom;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.uehvivu.domain.Account;
import vn.uehvivu.repository.AccountRepository;

/**
 * Staff accounts: administrators, and customer-care staff who may only look at orders and answer customers.
 * New accounts and reset passwords get a one-time password that the administrator hands over.
 */
@Service
public class StaffService {
  public static final Map<String, String> ROLES = Map.of("STAFF", "Nhân viên CSKH", "ADMIN", "Quản trị viên");

  public record Member(long id, String email, String fullName, String phone, String role, boolean locked) {
    public String roleLabel() {
      return ROLES.get(role);
    }
  }

  // No 0/O or 1/l/I: the password is often read out or typed by hand.
  private static final String LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
  private static final String COLUMNS =
      "SELECT id, email, full_name, phone, role, locked FROM accounts WHERE role IN ('ADMIN','STAFF')";
  private static final String TAKEN = "Email này đã có tài khoản. Hãy dùng email khác cho nhân viên.";

  private final SecureRandom random = new SecureRandom();
  private final JdbcTemplate db;
  private final AccountRepository accounts;
  private final PasswordEncoder encoder;
  private final SignedInSessions sessions;
  private final AdminLog log;

  public StaffService(
      JdbcTemplate db, AccountRepository accounts, PasswordEncoder encoder, SignedInSessions sessions, AdminLog log) {
    this.db = db;
    this.accounts = accounts;
    this.encoder = encoder;
    this.sessions = sessions;
    this.log = log;
  }

  private static Member member(java.sql.ResultSet rs, int n) throws java.sql.SQLException {
    return new Member(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5), rs.getBoolean(6));
  }

  /** Administrators first, then staff, by name. */
  public List<Member> list() {
    return db.query(COLUMNS + " ORDER BY CASE WHEN role='ADMIN' THEN 0 ELSE 1 END, full_name, id", StaffService::member);
  }

  private Member find(long id) {
    return db.query(COLUMNS + " AND id=?", StaffService::member, id).stream().findFirst()
        .orElseThrow(() -> new Problem(404, "Không tìm thấy nhân viên."));
  }

  /** Three groups of four letters and digits, for example "Xk7m-Pq3r-Tz9a". */
  String temporaryPassword() {
    var s = new StringBuilder();
    for (int i = 0; i < 12; i++) {
      if (i > 0 && i % 4 == 0) s.append('-');
      s.append(LETTERS.charAt(random.nextInt(LETTERS.length())));
    }
    return s.toString();
  }

  /** Creates the account and returns its one-time password. */
  @Transactional
  public String add(String fullName, String email, String phone, String role, String actor) {
    String name = fullName == null ? "" : fullName.trim();
    String mail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    String tel = phone == null ? "" : phone.trim();
    if (role == null || !ROLES.containsKey(role)) throw new Problem(400, "Vai trò không hợp lệ.");
    if (name.isEmpty() || name.length() > 100) throw new Problem(400, "Họ tên từ 1 đến 100 ký tự.");
    if (mail.length() > 160 || !mail.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) throw new Problem(400, "Email không hợp lệ.");
    if (!tel.isEmpty() && !tel.matches("[+0-9 ()-]{9,25}"))
      throw new Problem(400, "Số điện thoại gồm 9–25 ký tự: chữ số, khoảng trắng, + ( ) -.");
    if (accounts.findByEmail(mail).isPresent()) throw new Problem(409, TAKEN);
    String password = temporaryPassword();
    var a = new Account();
    a.email = mail;
    a.fullName = name;
    a.phone = tel.isEmpty() ? null : tel;
    a.role = role;
    a.password = encoder.encode(password);
    try {
      accounts.saveAndFlush(a);
    } catch (org.springframework.dao.DataIntegrityViolationException e) {
      throw new Problem(409, TAKEN);
    }
    log.record(actor, "STAFF", "Thêm tài khoản " + ROLES.get(role) + ": " + name + " (" + mail + ")", "/admin/staff");
    return password;
  }

  @Transactional
  public void setLocked(long id, boolean locked, String actor) {
    var m = find(id);
    if (m.email().equals(actor)) throw new Problem(409, "Bạn không thể tự khóa tài khoản của mình.");
    db.update("UPDATE accounts SET locked=? WHERE id=?", locked, id);
    if (locked) sessions.endAll(m.email());
    log.record(actor, "STAFF",
        (locked ? "Khóa" : "Mở khóa") + " tài khoản " + m.roleLabel() + ": " + m.fullName() + " (" + m.email() + ")",
        "/admin/staff");
  }

  /** Replaces the password with a new one-time password and signs the person out everywhere. */
  @Transactional
  public String resetPassword(long id, String actor) {
    var m = find(id);
    if (m.email().equals(actor)) throw new Problem(409, "Hãy đổi mật khẩu của chính bạn ở trang Tài khoản.");
    String password = temporaryPassword();
    db.update("UPDATE accounts SET password=? WHERE id=?", encoder.encode(password), id);
    sessions.endAll(m.email());
    log.record(actor, "STAFF", "Đặt lại mật khẩu cho " + m.roleLabel() + ": " + m.fullName() + " (" + m.email() + ")", "/admin/staff");
    return password;
  }
}
