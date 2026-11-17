package vn.uehvivu.service;

import java.time.format.DateTimeFormatter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import vn.uehvivu.domain.Booking;
import vn.uehvivu.repository.BookingRepository;

/**
 * Emails the booking contact when an order is created, paid, cancelled or refunded. Sending happens after the
 * change is committed and off the request thread; it is switched off until MAIL_USERNAME and MAIL_PASSWORD are set.
 */
@Component
public class BookingMail {
  public enum Kind { BOOKED, PAID, CANCELLED, REFUNDED }

  /** accessCode is only known when a guest order is created; it is never stored in plain text. */
  public record Event(Kind kind, long bookingId, String accessCode) {}

  private static final Logger log = LoggerFactory.getLogger(BookingMail.class);
  private final ObjectProvider<JavaMailSender> sender;
  private final BookingRepository bookings;
  private final boolean enabled;
  private final String from;
  private final String siteUrl;

  public BookingMail(
      ObjectProvider<JavaMailSender> sender, BookingRepository bookings,
      @Value("${spring.mail.username:}") String username, @Value("${spring.mail.password:}") String password,
      @Value("${app.mail.from:}") String from, @Value("${app.public-url:}") String siteUrl) {
    this.sender = sender;
    this.bookings = bookings;
    this.enabled = !username.isBlank() && !password.isBlank();
    this.from = from.isBlank() ? username : from;
    this.siteUrl = siteUrl.replaceAll("/+$", "");
  }

  public boolean enabled() {
    return enabled;
  }

  @Async
  @TransactionalEventListener(fallbackExecution = true)
  public void on(Event event) {
    if (!enabled) return;
    var b = bookings.findById(event.bookingId()).orElse(null);
    if (b == null || b.contactEmail == null || b.contactEmail.isBlank()) return;
    var message = new SimpleMailMessage();
    message.setFrom("UEHvivu <" + from + ">");
    message.setTo(b.contactEmail);
    message.setSubject(subject(event.kind(), b));
    message.setText(body(event, b));
    try {
      sender.getObject().send(message);
    } catch (RuntimeException e) {
      // The order itself is done; a mail server problem must not undo it.
      log.warn("Could not email {} about booking {}: {}", event.kind(), b.reference, e.getMessage());
    }
  }

  static String subject(Kind kind, Booking b) {
    return switch (kind) {
      case BOOKED -> "UEHvivu: đã giữ chỗ đơn " + b.reference;
      case PAID -> "UEHvivu: đã xác nhận thanh toán đơn " + b.reference;
      case CANCELLED -> "UEHvivu: đơn " + b.reference + " đã hủy";
      case REFUNDED -> "UEHvivu: đã hoàn tiền đơn " + b.reference;
    };
  }

  String body(Event event, Booking b) {
    var vn = java.time.ZoneId.of("Asia/Ho_Chi_Minh");
    var s = new StringBuilder("Xin chào " + b.contactName + ",\n\n");
    switch (event.kind()) {
      case BOOKED -> s.append("UEHvivu đã giữ chỗ cho bạn đến ")
          .append(b.expiresAt.atOffset(java.time.ZoneOffset.UTC).atZoneSameInstant(vn).format(DateTimeFormatter.ofPattern("HH:mm 'ngày' dd/MM/yyyy")))
          .append(" (giờ Việt Nam). Vui lòng thanh toán trước thời điểm này, nếu không chỗ sẽ được trả lại.\n");
      case PAID -> s.append("Chúng tôi đã nhận thanh toán. Đơn của bạn đã được xác nhận.\n");
      case CANCELLED -> s.append("Đơn của bạn đã được hủy.")
          .append(b.paymentStatus.equals("REFUND_REQUESTED") ? " Khoản đã thanh toán sẽ được hoàn lại; chúng tôi sẽ báo khi hoàn tất." : "")
          .append('\n');
      case REFUNDED -> s.append("Chúng tôi đã hoàn ").append(Format.vnd(b.total)).append(" cho đơn này.\n");
    }
    s.append("\nMã đơn: ").append(b.reference)
        .append("\nDịch vụ: ").append(b.offerTitle)
        .append("\nNgày đi: ").append(Format.day(b.startDate))
        .append("\nTổng tiền: ").append(Format.vnd(b.total)).append('\n');
    if (b.accountId == null) {
      if (event.accessCode() != null && !event.accessCode().isBlank())
        s.append("Mã truy cập: ").append(event.accessCode()).append(" (giữ riêng, không chia sẻ cho người khác)\n");
      s.append("\nXem đơn: vào trang Tra cứu đơn").append(siteUrl.isEmpty() ? "" : " " + siteUrl + "/booking-lookup")
          .append(", nhập mã đơn, số điện thoại và mã truy cập.\n");
    } else if (!siteUrl.isEmpty()) {
      s.append("\nXem đơn: ").append(siteUrl).append("/bookings/").append(b.id).append('\n');
    }
    s.append("\nNếu bạn không đặt đơn này, hãy bỏ qua email hoặc trả lời để báo cho chúng tôi.\nUEHvivu");
    return s.toString();
  }
}
