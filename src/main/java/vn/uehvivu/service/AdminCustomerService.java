package vn.uehvivu.service;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Customer accounts for staff: who they are, what they booked, and locking an account. Sample orders are not counted. */
@Service
public class AdminCustomerService {
  private static final Logger log = LoggerFactory.getLogger(AdminCustomerService.class);

  public record Customer(
      long id, String email, String fullName, String phone, boolean locked, long orders, BigDecimal spent,
      LocalDateTime lastOrderAt) {}

  public record Order(
      long id, String reference, String title, LocalDate startDate, BigDecimal total, String status,
      String paymentStatus, LocalDateTime createdAt) {}

  public record Detail(Customer customer, List<Order> orders, long reviews, long supportRequests) {}

  /** Columns 1-8 of a Customer; spending counts only confirmed and completed bookings. */
  private static final String CUSTOMER_COLUMNS =
      "a.id, a.email, a.full_name, a.phone, a.locked,"
          + " (SELECT COUNT(*) FROM bookings b WHERE b.account_id=a.id AND b.request_key NOT LIKE 'sample-%'),"
          + " (SELECT COALESCE(SUM(b.total),0) FROM bookings b WHERE b.account_id=a.id"
          + " AND b.status IN ('CONFIRMED','COMPLETED') AND b.request_key NOT LIKE 'sample-%'),"
          + " (SELECT MAX(b.created_at) FROM bookings b WHERE b.account_id=a.id AND b.request_key NOT LIKE 'sample-%')";

  private final JdbcTemplate db;
  private final SessionRegistry sessions;

  public AdminCustomerService(JdbcTemplate db, SessionRegistry sessions) {
    this.db = db;
    this.sessions = sessions;
  }

  private static LocalDateTime time(Timestamp t) {
    return t == null ? null : t.toLocalDateTime();
  }

  private static Customer customer(ResultSet rs, int n) throws SQLException {
    return new Customer(
        rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getBoolean(5), rs.getLong(6),
        rs.getBigDecimal(7), time(rs.getTimestamp(8)));
  }

  /** Customers matching a name, email or phone fragment (blank = all), most recent buyers first. */
  @Transactional(readOnly = true)
  public Page<Customer> page(String query, int page, int size) {
    String text = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
    // User text is matched literally: escape LIKE wildcards, including SQL Server's [ ] character classes.
    String like = "%" + text.replace("!", "!!").replace("%", "!%").replace("_", "!_").replace("[", "![") + "%";
    String from =
        " FROM accounts a WHERE a.role='CUSTOMER' AND (?='' OR LOWER(a.email) LIKE ? ESCAPE '!'"
            + " OR LOWER(a.full_name) LIKE ? ESCAPE '!' OR a.phone LIKE ? ESCAPE '!')";
    Long total = db.queryForObject("SELECT COUNT(*)" + from, Long.class, text, like, like, like);
    long count = total == null ? 0 : total;
    int last = (int) Math.max(0, (count - 1) / size), current = Math.min(page, last);
    var rows =
        db.query(
            "SELECT " + CUSTOMER_COLUMNS + from + " ORDER BY 8 DESC, a.id DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",
            AdminCustomerService::customer, text, like, like, like, current * size, size);
    return new PageImpl<>(rows, PageRequest.of(current, size), count);
  }

  @Transactional(readOnly = true)
  public Detail detail(long id) {
    var found =
        db.query("SELECT " + CUSTOMER_COLUMNS + " FROM accounts a WHERE a.id=? AND a.role='CUSTOMER'",
            AdminCustomerService::customer, id);
    if (found.isEmpty()) throw new Problem(404, "Không tìm thấy khách hàng.");
    var c = found.getFirst();
    var orders =
        db.query(
            "SELECT TOP 50 id, reference, offer_title, start_date, total, status, payment_status, created_at"
                + " FROM bookings WHERE account_id=? ORDER BY id DESC",
            (rs, n) ->
                new Order(
                    rs.getLong(1), rs.getString(2), rs.getString(3), rs.getObject(4, LocalDate.class),
                    rs.getBigDecimal(5), rs.getString(6), rs.getString(7), time(rs.getTimestamp(8))),
            id);
    Long reviews = db.queryForObject("SELECT COUNT(*) FROM reviews WHERE account_id=?", Long.class, id);
    Long support = db.queryForObject("SELECT COUNT(*) FROM support_requests WHERE account_email=?", Long.class, c.email());
    return new Detail(c, orders, reviews == null ? 0 : reviews, support == null ? 0 : support);
  }

  /** Locks or unlocks a customer account; locking also ends the customer's open sessions. Staff accounts are refused. */
  @Transactional
  public void setLocked(long id, boolean locked, String actor) {
    var emails = db.queryForList("SELECT email FROM accounts WHERE id=?", String.class, id);
    if (emails.isEmpty()) throw new Problem(404, "Không tìm thấy khách hàng.");
    if (db.update("UPDATE accounts SET locked=? WHERE id=? AND role='CUSTOMER'", locked, id) == 0)
      throw new Problem(409, "Không thể khóa tài khoản quản trị.");
    String email = emails.getFirst();
    if (locked)
      for (Object principal : sessions.getAllPrincipals())
        if (principal instanceof UserDetails user && user.getUsername().equals(email))
          sessions.getAllSessions(principal, false).forEach(SessionInformation::expireNow);
    log.info("Admin {} {} customer account {}", actor, locked ? "locked" : "unlocked", email);
  }
}
