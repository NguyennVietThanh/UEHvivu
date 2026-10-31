package vn.uehvivu.web;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class StorefrontTest {
  @Test
  void cardsShowTheDiscountedPriceTheQuoteCharges() {
    var display = new Display();
    assertEquals(new BigDecimal("818800"), display.discounted(new BigDecimal("890000"), 8));
    assertEquals(new BigDecimal("590000"), display.discounted(new BigDecimal("590000"), 0));
    assertEquals("/images/thumbs/dalat.jpg", display.offerThumb("TOUR", "dalat"));
    assertEquals("/service-images/7", display.offerThumb("TOUR", "upload7"));
    assertEquals("/images/service-bus.svg", display.offerThumb("BUS", "dalat"));
  }

  @Test
  void homeGridsKeepWholeRowsOfThree() {
    assertEquals(List.of(1, 2, 3), PageController.fullRows(List.of(1, 2, 3, 4, 5)));
    assertEquals(List.of(1, 2, 3, 4, 5, 6), PageController.fullRows(List.of(1, 2, 3, 4, 5, 6)));
    assertEquals(List.of(1, 2), PageController.fullRows(List.of(1, 2)));
  }

  @Test
  void photoCreditsKeepOnlyTheAuthorName() {
    assertEquals("Trantuonglam", PhotoCredits.artist("[//commons.wikimedia.org/wiki/User:Trantuonglam Trantuonglam]"));
    assertEquals("Steffen Schmitz", PhotoCredits.artist("Steffen Schmitz (more photos)"));
    assertEquals("Tycho", PhotoCredits.artist("[Tycho]  talk , http://shansov.net"));
    assertEquals("Dong Dang", PhotoCredits.artist("\nDong Dang"));
    assertEquals("Supanut Arunoprayote", PhotoCredits.artist("\n This Photo was taken by Supanut Arunoprayote.\n\nFeel free to use"));
  }
}
