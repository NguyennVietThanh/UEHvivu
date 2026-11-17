package vn.uehvivu.web;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.stereotype.Component;

@Component("display")
public class Display {
  public String offerImage(String kind, String imageKey) {
    if (imageKey != null && imageKey.matches("upload[0-9]+")) return "/service-images/" + imageKey.substring(6);
    return switch (kind) {
      case "BUS" -> "/images/service-bus.jpg";
      case "ROOM" -> "/images/service-room.jpg";
      default -> "/images/" + imageKey + ".jpg";
    };
  }

  private static final Map<String, Boolean> THUMBS = new java.util.concurrent.ConcurrentHashMap<>();

  /** Card-size (720px) version of a stock cover, so listing pages do not download 1600px photos. */
  public String offerThumb(String kind, String imageKey) {
    String full = offerImage(kind, imageKey);
    if (imageKey == null || !imageKey.matches("upload[0-9]+")) {
      if ("BUS".equals(kind)) return "/images/thumbs/service-bus.jpg";
      if ("ROOM".equals(kind)) return "/images/thumbs/service-room.jpg";
    }
    if (imageKey == null || !full.startsWith("/images/") || !full.endsWith(".jpg")) return full;
    return THUMBS.computeIfAbsent(imageKey, k -> new org.springframework.core.io.ClassPathResource("static/images/thumbs/" + k + ".jpg").exists())
        ? "/images/thumbs/" + imageKey + ".jpg"
        : full;
  }

  /** Price after the offer discount, rounded like the booking quote. */
  public BigDecimal discounted(BigDecimal price, int percent) {
    return price.subtract(price.multiply(BigDecimal.valueOf(percent)).divide(BigDecimal.valueOf(100), 0, java.math.RoundingMode.HALF_UP));
  }

  public String money(BigDecimal n) {
    return NumberFormat.getInstance(Locale.forLanguageTag("vi-VN")).format(n) + " ₫";
  }

  public String date(LocalDate d) {
    return d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
  }

  public String time(LocalDateTime d) {
    return d.atOffset(ZoneOffset.UTC)
        .atZoneSameInstant(ZoneId.of("Asia/Ho_Chi_Minh"))
        .format(DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy"));
  }

  /** Viet Nam calendar day of a UTC timestamp. */
  public String day(LocalDateTime d) {
    return d == null
        ? ""
        : d.atOffset(ZoneOffset.UTC)
            .atZoneSameInstant(ZoneId.of("Asia/Ho_Chi_Minh"))
            .format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
  }

  public String status(String s) {
    return switch (s) {
      case "PENDING_PAYMENT" -> "Chờ thanh toán";
      case "CONFIRMED" -> "Đã xác nhận";
      case "EXPIRED" -> "Hết hạn";
      case "CANCELLED" -> "Đã hủy";
      case "COMPLETED" -> "Hoàn thành";
      case "PENDING" -> "Chưa thanh toán";
      case "AWAITING_REVIEW" -> "Đã báo chuyển khoản · Chờ đối soát";
      case "SUCCEEDED" -> "Đã thanh toán";
      case "FAILED" -> "Thất bại";
      case "REFUND_REQUESTED" -> "Chờ đối soát hoàn tiền";
      case "REFUNDED" -> "Đã ghi nhận hoàn tiền";
      default -> s;
    };
  }
}
