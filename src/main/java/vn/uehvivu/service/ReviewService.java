package vn.uehvivu.service;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Verified customer reviews: one per booked service, written once that service has ended. */
@Service
public class ReviewService {
  private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

  public record Summary(double average, int count) {
    /** "4,8" for people. */
    public String averageText() {
      return String.format(Locale.forLanguageTag("vi-VN"), "%.1f", average);
    }

    /** "4.8" for CSS and structured data. */
    public String ratingValue() {
      return String.format(Locale.ROOT, "%.1f", average);
    }
  }

  public record ReviewView(long id, String author, int rating, String body, LocalDate date, boolean hidden) {
    public String dateText() {
      return date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }
  }

  /** One service of a booking: whether it can be reviewed now, and the customer's review if any. */
  public record Slot(long offerId, String title, boolean open, Integer rating, String body) {}

  private final JdbcTemplate db;
  private final AdminLog log;

  public ReviewService(JdbcTemplate db, AdminLog log) {
    this.db = db;
    this.log = log;
  }

  /** A service can be reviewed once it is over: the booking is completed, or confirmed and past its end date. */
  static boolean open(String status, LocalDate end, LocalDate today) {
    return status.equals("COMPLETED") || (status.equals("CONFIRMED") && end.isBefore(today));
  }

  /** "Nguyễn Viết Thanh" becomes "Thanh N.": reviews show a given name and family initial, never a full name. */
  static String shortName(String fullName) {
    var parts = fullName == null ? new String[0] : fullName.trim().split("\\s+");
    if (parts.length == 0 || parts[0].isEmpty()) return "Khách hàng";
    String given = parts[parts.length - 1];
    given = given.substring(0, 1).toUpperCase() + given.substring(1);
    String name = parts.length == 1 ? given : given + " " + parts[0].substring(0, 1).toUpperCase() + ".";
    return name.length() > 60 ? name.substring(0, 60) : name;
  }

  /** Visible ratings of every reviewed offer, keyed by offer id (one grouped query for listing pages). */
  public Map<Long, Summary> summaries() {
    var result = new HashMap<Long, Summary>();
    db.query(
        "SELECT offer_id, SUM(rating), COUNT(*) FROM reviews WHERE hidden=0 GROUP BY offer_id",
        rs -> {
          result.put(rs.getLong(1), new Summary(rs.getDouble(2) / rs.getInt(3), rs.getInt(3)));
        });
    return result;
  }

  /** Latest reviews of an offer; staff also see hidden ones so they can restore them. */
  public List<ReviewView> forOffer(long offerId, boolean includeHidden) {
    return db.query(
        "SELECT TOP 20 id, author_name, rating, body, created_at, hidden FROM reviews WHERE offer_id=?"
            + (includeHidden ? "" : " AND hidden=0")
            + " ORDER BY id DESC",
        (rs, n) ->
            new ReviewView(
                rs.getLong(1),
                rs.getString(2),
                rs.getInt(3),
                rs.getString(4),
                rs.getTimestamp(5).toLocalDateTime().atOffset(ZoneOffset.UTC).atZoneSameInstant(VN).toLocalDate(),
                rs.getBoolean(6)),
        offerId);
  }

  /** A review with the service it belongs to, for the staff review list. */
  public record StaffReview(long offerId, String offerTitle, ReviewView review) {}

  /** The latest 100 reviews of every service, or only the hidden ones. */
  public List<StaffReview> latest(boolean hiddenOnly) {
    return db.query(
        "SELECT TOP 100 r.id, r.author_name, r.rating, r.body, r.created_at, r.hidden, r.offer_id, o.title"
            + " FROM reviews r JOIN offers o ON o.id=r.offer_id"
            + (hiddenOnly ? " WHERE r.hidden=1" : "")
            + " ORDER BY r.id DESC",
        (rs, n) ->
            new StaffReview(
                rs.getLong(7),
                rs.getString(8),
                new ReviewView(
                    rs.getLong(1),
                    rs.getString(2),
                    rs.getInt(3),
                    rs.getString(4),
                    rs.getTimestamp(5).toLocalDateTime().atOffset(ZoneOffset.UTC).atZoneSameInstant(VN).toLocalDate(),
                    rs.getBoolean(6))));
  }

  /** The services of a customer's booking, in booking order, with their review state. */
  public List<Slot> slots(long bookingId, String email) {
    LocalDate today = LocalDate.now(VN);
    return db.query(
        "SELECT i.offer_id, MIN(i.title), MAX(i.end_date), b.status, r.rating, r.body FROM bookings b"
            + " JOIN accounts a ON a.id=b.account_id JOIN booking_items i ON i.booking_id=b.id"
            + " LEFT JOIN reviews r ON r.booking_id=b.id AND r.offer_id=i.offer_id"
            + " WHERE b.id=? AND a.email=? GROUP BY i.offer_id, b.status, r.rating, r.body ORDER BY MIN(i.id)",
        (rs, n) ->
            new Slot(
                rs.getLong(1),
                rs.getString(2),
                open(rs.getString(4), rs.getObject(3, LocalDate.class), today),
                rs.getObject(5, Integer.class),
                rs.getString(6)),
        bookingId,
        email);
  }

  private record Target(long accountId, String fullName, String status, LocalDate end) {}

  /** Creates or edits the customer's review of one service in their booking. */
  @Transactional
  public Slot save(String email, long bookingId, long offerId, int rating, String body) {
    if (rating < 1 || rating > 5) throw new Problem(400, "Vui lòng chọn từ 1 đến 5 sao.");
    String text = body == null ? "" : body.trim();
    if (text.length() > 1000) throw new Problem(400, "Nhận xét tối đa 1.000 ký tự.");
    var targets =
        db.query(
            "SELECT a.id, a.full_name, b.status, MAX(i.end_date) FROM bookings b JOIN accounts a ON a.id=b.account_id"
                + " JOIN booking_items i ON i.booking_id=b.id WHERE b.id=? AND a.email=? AND i.offer_id=?"
                + " GROUP BY a.id, a.full_name, b.status",
            (rs, n) -> new Target(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getObject(4, LocalDate.class)),
            bookingId,
            email,
            offerId);
    if (targets.isEmpty()) throw new Problem(404, "Không tìm thấy dịch vụ này trong đơn của bạn.");
    var target = targets.getFirst();
    if (!open(target.status(), target.end(), LocalDate.now(VN)))
      throw new Problem(409, "Bạn có thể đánh giá sau khi chuyến đi kết thúc.");
    String edit = "UPDATE reviews SET rating=?, body=? WHERE booking_id=? AND offer_id=?";
    if (db.update(edit, rating, text, bookingId, offerId) == 0)
      try {
        db.update(
            "INSERT INTO reviews(booking_id, offer_id, account_id, author_name, rating, body, hidden, created_at)"
                + " VALUES(?,?,?,?,?,?,?,?)",
            bookingId, offerId, target.accountId(), shortName(target.fullName()), rating, text, false,
            LocalDateTime.now(ZoneOffset.UTC));
      } catch (DuplicateKeyException race) {
        db.update(edit, rating, text, bookingId, offerId);
      }
    return new Slot(offerId, null, true, rating, text);
  }

  /** Staff hide a review instead of deleting it, so it can be restored. */
  public void setHidden(long reviewId, boolean hidden, String actor) {
    var found = db.queryForList(
        "SELECT r.author_name, r.rating, o.title FROM reviews r JOIN offers o ON o.id=r.offer_id WHERE r.id=?", reviewId);
    if (found.isEmpty() || db.update("UPDATE reviews SET hidden=? WHERE id=?", hidden, reviewId) == 0)
      throw new Problem(404, "Không tìm thấy đánh giá.");
    var r = found.getFirst();
    log.record(actor, "REVIEW", (hidden ? "Ẩn" : "Hiện lại") + " đánh giá " + r.get("rating") + "★ của " + r.get("author_name")
        + " về “" + r.get("title") + "”", "/admin/reviews");
  }
}
