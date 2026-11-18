package vn.uehvivu.service;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.*;
import vn.uehvivu.config.SecurityConfig;
import vn.uehvivu.web.Display;

class CoreUtilityTest {
  @Test
  void vietnamesePhoneNumbersCompareTheSameWithOrWithoutTheCountryCode() {
    for (String written : List.of("0901234567", "+84901234567", "+84 901 234 567", "84901234567", "0084901234567", "+84 (0) 901 234 567", "090.123.4567"))
      assertEquals("0901234567", BookingService.phoneDigits(written), written);
    assertEquals("0281234567", BookingService.phoneDigits("+84 28 1234 567"));
    assertNotEquals("0901234567", BookingService.phoneDigits("0901234568"));
    assertEquals("", BookingService.phoneDigits(null));
  }

  @Test
  void passwordRulesCoverLengthAndUtf8ByteLimit() {
    assertFalse(AccountService.validPassword(null));
    assertFalse(AccountService.validPassword("123456789"));
    assertTrue(AccountService.validPassword("1234567890"));
    assertTrue(AccountService.validPassword("Mật-khẩu-đủ-dài"));
    assertFalse(AccountService.validPassword("😀".repeat(19)));
  }

  @Test
  void securityOnlyAcceptsLocalReturnPathsAndEncodesThem() {
    assertTrue(SecurityConfig.isLocalPath("/offers/1?tab=lich-trinh"));
    for (String unsafe : Arrays.asList(null, "", "offers/1", "//evil.test", "/\\evil.test", "https://evil.test", "/has space"))
      assertFalse(SecurityConfig.isLocalPath(unsafe), String.valueOf(unsafe));
    assertEquals("/login", SecurityConfig.withNext("/login", "https://evil.test"));
    assertEquals("/login?next=/cart", SecurityConfig.withNext("/login", "/cart"));
    assertEquals("/login?error&next=/offers/1", SecurityConfig.withNext("/login?error", "/offers/1"));
  }

  @Test
  void contentParserAndSlugHandleHeadingsListsParagraphsAndVietnamese() {
    var blocks = ContentService.blocks("Dòng một\ndòng hai\n\n## Tiêu đề\n- Mục A\n- Mục B\nĐoạn cuối");
    assertEquals(List.of("p", "h2", "ul", "p"), blocks.stream().map(ContentService.Block::type).toList());
    assertEquals("Dòng một dòng hai", blocks.get(0).text());
    assertEquals(List.of("Mục A", "Mục B"), blocks.get(2).items());
    assertEquals("di-da-lat-mua-dong", ContentService.slugify("Đi Đà Lạt mùa đông"));
    assertTrue(ContentService.slugify("Một tiêu đề rất dài ".repeat(20)).length() <= 80);
    assertFalse(ContentService.slugify("Một tiêu đề rất dài ".repeat(20)).endsWith("-"));
  }

  @Test
  void pagingClampsNegativeAndPastEndPages() {
    var calls = new ArrayList<Integer>();
    java.util.function.IntFunction<Page<String>> query =
        page -> {
          calls.add(page);
          List<String> content = page == 2 ? List.of("last") : page < 2 ? List.of("item") : List.of();
          return new PageImpl<>(content, PageRequest.of(page, 2), 5);
        };
    assertEquals(0, Pages.clamped(-9, query).getNumber());
    assertEquals(2, Pages.clamped(99, query).getNumber());
    assertEquals(List.of(0, 99, 2), calls);
  }

  @Test
  void displayAndStoredFormattingUseVietnameseTimeAndLabels() {
    var display = new Display();
    assertTrue(display.money(BigDecimal.valueOf(1234567)).endsWith(" ₫"));
    assertEquals("06/11/2026", display.date(LocalDate.of(2026, 11, 6)));
    assertEquals("14:30 06/11/2026", display.time(LocalDateTime.of(2026, 11, 6, 7, 30)));
    assertEquals("", display.day(null));
    assertEquals("06/11/2026", display.day(LocalDateTime.of(2026, 11, 5, 17, 0)));
    assertEquals("Đã xác nhận", display.status("CONFIRMED"));
    assertEquals("CUSTOM", display.status("CUSTOM"));
    assertTrue(Format.vnd(BigDecimal.valueOf(1234567)).endsWith(" ₫"));
    assertEquals("Thứ Sáu 06/11", Format.night(LocalDate.of(2026, 11, 6)));
  }

  @Test
  void problemKeepsHttpStatusAndSafeMessage() {
    var problem = new Problem(409, "Xung đột dữ liệu");
    assertEquals(409, problem.status);
    assertEquals("Xung đột dữ liệu", problem.getMessage());
  }
}
