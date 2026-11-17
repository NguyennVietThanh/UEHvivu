package vn.uehvivu.service;

import java.time.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Guest orders keep personal data only while it is needed: once the trip ended app.guest-retention-months ago
 * and nothing is left to settle, names, phone, email, travelers and support texts are erased. The reference,
 * amounts, status and payments stay for accounting.
 */
@Component
public class GuestDataRetention {
  private static final Logger log = LoggerFactory.getLogger(GuestDataRetention.class);
  static final String ERASED = "Đã xóa theo chính sách lưu trữ";

  private final JdbcTemplate db;
  private final int months;

  public GuestDataRetention(JdbcTemplate db, @Value("${app.guest-retention-months:24}") int months) {
    this.db = db;
    this.months = months;
  }

  @Scheduled(cron = "0 30 3 * * *", zone = "Asia/Ho_Chi_Minh")
  public void run() {
    int erased = eraseEndedBefore(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).minusMonths(months));
    if (erased > 0) log.info("Erased personal data of {} guest orders older than {} months", erased, months);
  }

  /** Erases guest orders whose last service day is before the date; returns how many. A refund still owed keeps the data. */
  @Transactional
  public int eraseEndedBefore(LocalDate endedBefore) {
    var ids =
        db.queryForList(
            "SELECT b.id FROM bookings b WHERE b.account_id IS NULL AND b.phone<>''"
                + " AND b.status IN ('COMPLETED','CANCELLED','EXPIRED') AND b.payment_status<>'REFUND_REQUESTED'"
                + " AND COALESCE((SELECT MAX(i.end_date) FROM booking_items i WHERE i.booking_id=b.id), b.start_date)<?",
            Long.class, endedBefore);
    for (Long id : ids) {
      db.update("DELETE FROM booking_travelers WHERE booking_id=?", id);
      db.update("UPDATE support_requests SET account_email='', subject=?, message=?, reply=NULL WHERE booking_id=?", ERASED, ERASED, id);
      db.update("UPDATE bookings SET contact_name=?, phone='', contact_email='', guest_access_hash=NULL WHERE id=?", "Khách đã ẩn", id);
    }
    return ids.size();
  }
}
