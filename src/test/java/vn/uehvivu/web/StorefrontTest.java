package vn.uehvivu.web;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class StorefrontTest {
  @org.junit.jupiter.api.Test
  void vehicleAndRoomUseTheirOwnDefaultPhotosButUploadsStillWin() {
    var display = new Display();
    org.junit.jupiter.api.Assertions.assertEquals("/images/service-bus.jpg", display.offerImage("BUS", "dalat"));
    org.junit.jupiter.api.Assertions.assertEquals("/images/thumbs/service-bus.jpg", display.offerThumb("BUS", "dalat"));
    org.junit.jupiter.api.Assertions.assertEquals("/images/service-room.jpg", display.offerImage("ROOM", "phuquoc"));
    org.junit.jupiter.api.Assertions.assertEquals("/images/thumbs/service-room.jpg", display.offerThumb("ROOM", "phuquoc"));
    org.junit.jupiter.api.Assertions.assertEquals("/service-images/12", display.offerImage("ROOM", "upload12"));
    org.junit.jupiter.api.Assertions.assertEquals("/service-images/12", display.offerThumb("BUS", "upload12"));
    for (String kind : List.of("bus", "room")) {
      assertTrue(new org.springframework.core.io.ClassPathResource("static/images/service-" + kind + ".jpg").exists());
      for (int position = 2; position <= 5; position++) {
        assertTrue(new org.springframework.core.io.ClassPathResource("static/images/service-" + kind + "-" + position + ".jpg").exists());
        assertTrue(new org.springframework.core.io.ClassPathResource("static/images/thumbs/service-" + kind + "-" + position + ".jpg").exists());
      }
    }
  }
  @Test
  void cardsShowTheDiscountedPriceTheQuoteCharges() {
    var display = new Display();
    assertEquals(new BigDecimal("818800"), display.discounted(new BigDecimal("890000"), 8));
    assertEquals(new BigDecimal("590000"), display.discounted(new BigDecimal("590000"), 0));
    assertEquals("/images/thumbs/dalat.jpg", display.offerThumb("TOUR", "dalat"));
    assertEquals("/service-images/7", display.offerThumb("TOUR", "upload7"));
    assertEquals("/images/thumbs/service-bus.jpg", display.offerThumb("BUS", "dalat"));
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
