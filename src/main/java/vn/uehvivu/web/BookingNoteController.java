package vn.uehvivu.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.time.*;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import vn.uehvivu.service.Problem;

/** Staff-only notes on a booking; kept out of booking_history, which the customer sees. */
@RestController
@RequestMapping("/api/v1/admin")
public class BookingNoteController {
  private final JdbcTemplate db;

  public BookingNoteController(JdbcTemplate db) {
    this.db = db;
  }

  public record NoteInput(@NotNull Long bookingId, @NotBlank @Size(max = 1000) String body) {}

  @PostMapping("/notes")
  public Map<String, Boolean> add(Principal p, @Valid @RequestBody NoteInput in) {
    if (db.queryForObject("SELECT COUNT(*) FROM bookings WHERE id=?", Integer.class, in.bookingId()) == 0)
      throw new Problem(404, "Không tìm thấy đơn.");
    db.update(
        "INSERT INTO booking_notes(booking_id, author_email, body, created_at) VALUES(?,?,?,?)",
        in.bookingId(), p.getName(), in.body().trim(), LocalDateTime.now(ZoneOffset.UTC));
    return Map.of("saved", true);
  }
}
