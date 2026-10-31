package vn.uehvivu.service;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ReviewRulesTest {
  @Test
  void reviewsOpenOnlyAfterTheServiceHasEnded() {
    var today = LocalDate.of(2026, 10, 31);
    assertTrue(ReviewService.open("COMPLETED", today.plusDays(3), today));
    assertTrue(ReviewService.open("CONFIRMED", today.minusDays(1), today));
    assertFalse(ReviewService.open("CONFIRMED", today, today));
    assertFalse(ReviewService.open("PENDING_PAYMENT", today.minusDays(5), today));
    assertFalse(ReviewService.open("CANCELLED", today.minusDays(5), today));
  }

  @Test
  void reviewersAreShownByGivenNameAndFamilyInitial() {
    assertEquals("Thanh N.", ReviewService.shortName("Nguyễn Viết Thanh"));
    assertEquals("An Đ.", ReviewService.shortName("  đỗ   an "));
    assertEquals("Linh", ReviewService.shortName("Linh"));
    assertEquals("Khách hàng", ReviewService.shortName(" "));
    assertEquals("4,8", new ReviewService.Summary(4.75, 4).averageText());
    assertEquals("4.8", new ReviewService.Summary(4.75, 4).ratingValue());
  }
}
