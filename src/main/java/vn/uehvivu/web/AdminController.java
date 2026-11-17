package vn.uehvivu.web;

import java.security.Principal;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import vn.uehvivu.service.*;

/** Staff pages beside the /admin dashboard: bookings, customers, reviews, staff accounts and the action log. All live under the admin shell. */
@Controller
@RequestMapping("/admin")
public class AdminController {
  private final BookingService booking;
  private final ReviewService reviews;
  private final AdminCustomerService customers;
  private final StaffService staff;
  private final AdminLog log;
  private final JdbcTemplate db;

  public AdminController(
      BookingService booking, ReviewService reviews, AdminCustomerService customers, StaffService staff, AdminLog log,
      JdbcTemplate db) {
    this.booking = booking;
    this.reviews = reviews;
    this.customers = customers;
    this.staff = staff;
    this.log = log;
    this.db = db;
  }

  @GetMapping("/staff")
  public String staff(Model m) {
    m.addAttribute("members", staff.list());
    return "admin-staff";
  }

  @GetMapping("/activity")
  public String activity(
      @RequestParam(required = false) String actor, @RequestParam(required = false) String area,
      @RequestParam(required = false) String page, Model m) {
    String who = actor == null || actor.length() > 160 ? "" : actor.trim();
    String what = area != null && AdminLog.AREAS.containsKey(area) ? area : "";
    var result = log.page(who, what, PageNav.index(page), 30);
    var filters = new HashMap<String, String>();
    filters.put("actor", who);
    filters.put("area", what);
    m.addAttribute("entries", result.getContent());
    m.addAttribute("nav", PageNav.of(result, "thao tác", PageNav.links("/admin/activity", filters)));
    m.addAttribute("actors", log.actors());
    m.addAttribute("areas", AdminLog.AREAS);
    m.addAttribute("actor", who);
    m.addAttribute("area", what);
    return "admin-activity";
  }

  @GetMapping("/customers")
  public String customers(@RequestParam(required = false) String q, @RequestParam(required = false) String page, Model m) {
    if (q != null && q.length() > 100) throw new Problem(400, "Từ khóa tối đa 100 ký tự.");
    var result = customers.page(q, PageNav.index(page), 20);
    var filters = new HashMap<String, String>();
    filters.put("q", q);
    m.addAttribute("customers", result.getContent());
    m.addAttribute("nav", PageNav.of(result, "khách hàng", PageNav.links("/admin/customers", filters)));
    m.addAttribute("q", q == null ? "" : q);
    return "admin-customers";
  }

  @GetMapping("/customers/{id}")
  public String customer(@PathVariable long id, Model m) {
    m.addAttribute("detail", customers.detail(id));
    return "admin-customer";
  }

  private static final int EXPORT_LIMIT = 5000;
  private static final Set<String> STATUSES = Set.of("PENDING_PAYMENT", "CONFIRMED", "EXPIRED", "CANCELLED", "COMPLETED");
  private static final Set<String> PAYMENTS = Set.of("PENDING", "AWAITING_REVIEW", "SUCCEEDED", "FAILED", "REFUND_REQUESTED", "REFUNDED");

  /** A spreadsheet cell: quoted, and text that Excel would run as a formula (= + - @) is kept as plain text. */
  static String csvCell(Object value) {
    String s = value == null ? "" : value.toString();
    if (!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) s = "'" + s;
    return "\"" + s.replace("\"", "\"\"") + "\"";
  }

  /** The orders the admin list is filtered to (same parameters), up to 5,000 rows, as UTF-8 CSV that Excel opens with accents intact. */
  @GetMapping("/exports/bookings.csv")
  public org.springframework.http.ResponseEntity<byte[]> exportBookings(
      @RequestParam(required = false) String q, @RequestParam(required = false) String status,
      @RequestParam(required = false) String payment, @RequestParam(required = false) LocalDate from,
      @RequestParam(required = false) LocalDate to, @RequestParam(defaultValue = "false") boolean samples,
      @RequestParam(defaultValue = "created") String sort, Principal p) {
    if ((status != null && !status.isBlank() && !STATUSES.contains(status))
        || (payment != null && !payment.isBlank() && !PAYMENTS.contains(payment))
        || (q != null && q.length() > 100))
      throw new Problem(400, "Bộ lọc xuất file không hợp lệ.");
    var filter = new Dtos.BookingFilter(q, blank(status), blank(payment), from, to, samples, sort.equals("start"));
    var display = new Display();
    var csv = new StringBuilder("\uFEFF");
    csv.append(String.join(",", List.of("Mã đơn", "Dịch vụ", "Người liên hệ", "Email tài khoản", "Điện thoại", "Ngày đi",
            "Số khách", "Số phòng", "Số đêm", "Tổng tiền (VND)", "Trạng thái đơn", "Thanh toán", "Tạo lúc").stream().map(AdminController::csvCell).toList()))
        .append("\r\n");
    int written = 0;
    for (int page = 0; written < EXPORT_LIMIT; page++) {
      var result = booking.search(filter, page, 500);
      var emails = booking.emails(result.getContent().stream().map(b -> b.accountId).toList());
      for (var b : result.getContent()) {
        if (written++ >= EXPORT_LIMIT) break;
        csv.append(String.join(",", List.of(b.reference, b.offerTitle, b.contactName, Objects.toString(emails.get(b.accountId), b.contactEmail),
                    b.phone, display.date(b.startDate), b.guests, b.rooms, b.nights,
                    // Whole dong without separators, so Excel reads the same number in any locale.
                    b.total.setScale(0, java.math.RoundingMode.HALF_UP).toPlainString(),
                    display.status(b.status), display.status(b.paymentStatus), display.time(b.createdAt))
                .stream().map(AdminController::csvCell).toList()))
            .append("\r\n");
      }
      if (!result.hasNext()) break;
    }
    // Customer contact details leave the system here, so every export is on the record.
    log.record(p.getName(), "EXPORT", "Xuất CSV " + Math.min(written, EXPORT_LIMIT) + " đơn hàng"
        + (blank(status) == null ? "" : " · trạng thái " + display.status(status))
        + (blank(payment) == null ? "" : " · thanh toán " + display.status(payment))
        + (blank(q) == null ? "" : " · tìm \"" + q.trim() + "\""), null);
    String name = "don-hang-" + LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")) + ".csv";
    return org.springframework.http.ResponseEntity.ok()
        .contentType(org.springframework.http.MediaType.parseMediaType("text/csv;charset=UTF-8"))
        .header("Content-Disposition", "attachment; filename=\"" + name + "\"")
        .body(csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
  }

  private static String blank(String value) {
    return value == null || value.isBlank() ? null : value;
  }

  public record Note(String author, String body, LocalDateTime createdAt) {}

  @GetMapping("/bookings/{id}")
  public String booking(@PathVariable Long id, Principal p, Model m) {
    var b = booking.owned(id, p.getName());
    if (b.status.equals("PENDING_PAYMENT") && !b.expiresAt.isAfter(booking.now())) b = booking.expire(id);
    m.addAttribute("booking", b);
    m.addAttribute("customer", b.accountId==null?null:booking.accounts().findById(b.accountId).orElse(null));
    m.addAttribute("items", booking.items(id));
    m.addAttribute("travelers", booking.travelers(id));
    m.addAttribute("payments", booking.payments().findByBookingIdOrderByIdAsc(id));
    m.addAttribute("history", booking.histories().findByBookingIdOrderByIdAsc(id));
    m.addAttribute(
        "notes",
        db.query(
            "SELECT author_email, body, created_at FROM booking_notes WHERE booking_id=? ORDER BY id DESC",
            (rs, n) -> new Note(rs.getString(1), rs.getString(2), rs.getTimestamp(3).toLocalDateTime()),
            id));
    // Completion is only allowed once every service of the booking has ended.
    LocalDate end = booking.items(id).stream().map(i -> i.endDate).max(LocalDate::compareTo).orElse(b.startDate);
    m.addAttribute("tripOver", end.isBefore(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))));
    return "admin-booking";
  }

  @GetMapping("/reviews")
  public String reviews(@RequestParam(defaultValue = "false") boolean hidden, Model m) {
    m.addAttribute("reviews", reviews.latest(hidden));
    m.addAttribute("hiddenOnly", hidden);
    return "admin-reviews";
  }
}
