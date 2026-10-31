package vn.uehvivu.web;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.*;

class PageNavTest {
  @Test
  void showsFirstLastAndNeighboursWithGaps() {
    assertEquals(List.of(0), PageNav.numbers(0, 1));
    assertEquals(List.of(0, 1, 2, 3, 4, 5, 6), PageNav.numbers(3, 7));
    assertEquals(List.of(0, -1, 4, 5, 6, -1, 11), PageNav.numbers(5, 12));
    // A single hidden page is shown as its number rather than "…".
    assertEquals(List.of(0, 1, 2, 3, 4, -1, 8), PageNav.numbers(3, 9));
  }

  @Test
  void linksKeepFiltersAndSummariesCountItems() {
    var links = PageNav.links("/explore", new LinkedHashMap<>(Map.of("q", "đà lạt")));
    assertEquals("/explore?q=%C4%91%C3%A0%20l%E1%BA%A1t", links.apply(1));
    assertTrue(links.apply(3).endsWith("&page=3"));
    var page = new PageImpl<>(List.of("a", "b"), PageRequest.of(1, 12), 14);
    var nav = PageNav.of(page, "lựa chọn", links);
    assertEquals("Hiển thị 13–14 trong 14 lựa chọn", nav.summary());
    assertTrue(nav.visible());
    assertNull(nav.next());
    assertEquals(links.apply(1), nav.prev());
  }

  @Test
  void invalidPageParametersMeanTheFirstPage() {
    assertEquals(0, PageNav.index(null));
    assertEquals(0, PageNav.index("abc"));
    assertEquals(0, PageNav.index("-4"));
    assertEquals(2, PageNav.index(" 3 "));
  }
}
