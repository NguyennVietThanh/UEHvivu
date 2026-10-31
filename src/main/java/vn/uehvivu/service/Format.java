package vn.uehvivu.service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Vietnamese text used in stored snapshots and quote details. */
final class Format {
  private static final String[] WEEKDAYS = {
    "Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ nhật"
  };

  private Format() {}

  static String vnd(BigDecimal amount) {
    return NumberFormat.getInstance(Locale.forLanguageTag("vi-VN")).format(amount) + " ₫";
  }

  /** For example "Thứ Sáu 06/11". */
  static String night(LocalDate date) {
    return WEEKDAYS[date.getDayOfWeek().getValue() - 1]
        + " "
        + date.format(DateTimeFormatter.ofPattern("dd/MM"));
  }

  /** For example "03/11/2026". */
  static String day(LocalDate date) {
    return date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
  }
}
