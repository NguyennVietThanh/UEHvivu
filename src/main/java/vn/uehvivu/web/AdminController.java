package vn.uehvivu.web;

import java.security.Principal;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import vn.uehvivu.service.*;

/** Staff pages beside the /admin dashboard: one booking in full, and every review. All live under the admin shell. */
@Controller
@RequestMapping("/admin")
public class AdminController {
  private final BookingService booking;
  private final ReviewService reviews;
  private final JdbcTemplate db;

  public AdminController(BookingService booking, ReviewService reviews, JdbcTemplate db) {
    this.booking = booking;
    this.reviews = reviews;
    this.db = db;
  }

  public record Note(String author, String body, LocalDateTime createdAt) {}

  @GetMapping("/bookings/{id}")
  public String booking(@PathVariable Long id, Principal p, Model m) {
    var b = booking.owned(id, p.getName());
    if (b.status.equals("PENDING_PAYMENT") && !b.expiresAt.isAfter(booking.now())) b = booking.expire(id);
    m.addAttribute("booking", b);
    m.addAttribute("customer", booking.accounts().findById(b.accountId).orElse(null));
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
