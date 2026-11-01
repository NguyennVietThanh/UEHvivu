package vn.uehvivu.service;

import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Figures for the admin dashboard and the work waiting for staff. Seeded sample orders are left out. */
@Service
public class AdminOverviewService {
  private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final String REAL = " b.request_key NOT LIKE 'sample-%' ";
  private static final String[] WEEKDAYS = {"Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ nhật"};

  /** Things staff should act on; each maps to a filtered list or page. */
  public record Todo(long awaitingTransfer, long refundRequests, long holding, long toComplete, long chatWaiting, long supportOpen) {
    /** Order work, shown as the badge on "Đơn hàng". */
    public long orders() {
      return awaitingTransfer + refundRequests + toComplete;
    }

    public long total() {
      return orders() + holding + chatWaiting + supportOpen;
    }
  }

  public record Overview(
      String todayText, BigDecimal revenueToday, BigDecimal revenueMonth, long ordersToday, long ordersMonth,
      long seatsTaken, long seatsTotal, ReviewService.Summary rating) {
    /** Share of the next 7 days' capacity already held or sold, or null when nothing is on sale. */
    public Integer fillPercent() {
      return seatsTotal == 0 ? null : (int) Math.round(100.0 * seatsTaken / seatsTotal);
    }
  }

  private final JdbcTemplate db;

  public AdminOverviewService(JdbcTemplate db) {
    this.db = db;
  }

  /** Start of a Viet Nam calendar day as the UTC timestamp the tables store. */
  private static LocalDateTime utc(LocalDate day) {
    return day.atStartOfDay(VN).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
  }

  private long count(String sql, Object... args) {
    Long n = db.queryForObject(sql, Long.class, args);
    return n == null ? 0 : n;
  }

  @Transactional(readOnly = true)
  public Todo todo() {
    LocalDate today = LocalDate.now(VN);
    return new Todo(
        count("SELECT COUNT(*) FROM bookings b WHERE b.payment_status='AWAITING_REVIEW' AND" + REAL),
        count("SELECT COUNT(*) FROM bookings b WHERE b.payment_status='REFUND_REQUESTED' AND" + REAL),
        count("SELECT COUNT(*) FROM bookings b WHERE b.status='PENDING_PAYMENT' AND b.payment_status='PENDING' AND b.expires_at>? AND" + REAL,
            LocalDateTime.now(ZoneOffset.UTC)),
        count("SELECT COUNT(*) FROM bookings b WHERE b.status='CONFIRMED' AND" + REAL
            + "AND (SELECT MAX(i.end_date) FROM booking_items i WHERE i.booking_id=b.id)<?", today),
        count("SELECT COUNT(*) FROM chat_messages c JOIN (SELECT customer_email, MAX(id) AS last_id FROM chat_messages"
            + " GROUP BY customer_email) t ON c.id=t.last_id WHERE c.from_admin=0"),
        count("SELECT COUNT(*) FROM support_requests WHERE replied_at IS NULL"));
  }

  @Transactional(readOnly = true)
  public Overview overview() {
    LocalDate today = LocalDate.now(VN);
    LocalDateTime dayStart = utc(today), monthStart = utc(today.withDayOfMonth(1));
    String paid = "SELECT COALESCE(SUM(p.amount),0) FROM payments p JOIN bookings b ON b.id=p.booking_id"
        + " WHERE p.status='SUCCEEDED' AND p.created_at>=? AND" + REAL;
    String created = "SELECT COUNT(*) FROM bookings b WHERE b.created_at>=? AND" + REAL;
    long[] seats = new long[2];
    db.query(
        "SELECT COALESCE(SUM(reserved),0), COALESCE(SUM(capacity),0) FROM stocks WHERE service_date BETWEEN ? AND ?",
        rs -> {
          seats[0] = rs.getLong(1);
          seats[1] = rs.getLong(2);
        },
        today, today.plusDays(6));
    var rating = new ReviewService.Summary[1];
    db.query("SELECT SUM(rating), COUNT(*) FROM reviews WHERE hidden=0", rs -> {
      if (rs.getInt(2) > 0) rating[0] = new ReviewService.Summary(rs.getDouble(1) / rs.getInt(2), rs.getInt(2));
    });
    return new Overview(
        WEEKDAYS[today.getDayOfWeek().getValue() - 1] + ", " + today.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")),
        db.queryForObject(paid, BigDecimal.class, dayStart),
        db.queryForObject(paid, BigDecimal.class, monthStart),
        count(created, dayStart),
        count(created, monthStart),
        seats[0],
        seats[1],
        rating[0]);
  }
}
