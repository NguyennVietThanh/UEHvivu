package vn.uehvivu.web;

import java.util.*;
import java.util.function.IntFunction;
import org.springframework.data.domain.Page;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Pager for server-rendered lists. Links are built here so they keep the current filters; a link
 * with a null href is a gap ("…"). Page numbers in URLs start at 1.
 */
public record PageNav(
    String summary, String prev, String next, List<Link> links, boolean visible) {
  public record Link(String label, String href, boolean current) {}

  public static PageNav of(Page<?> page, String noun, IntFunction<String> href) {
    int current = page.getNumber(), total = page.getTotalPages();
    var links = new ArrayList<Link>();
    for (int n : numbers(current, total))
      links.add(
          n < 0
              ? new Link("…", null, false)
              : new Link(String.valueOf(n + 1), href.apply(n + 1), n == current));
    long first = (long) current * page.getSize() + 1;
    long last = (long) current * page.getSize() + page.getNumberOfElements();
    String summary =
        page.getTotalElements() == 0
            ? ""
            : "Hiển thị " + first + "–" + last + " trong " + page.getTotalElements() + " " + noun;
    return new PageNav(
        summary,
        current > 0 ? href.apply(current) : null,
        current + 1 < total ? href.apply(current + 2) : null,
        links,
        total > 1);
  }

  /** 0-based pages to show: first, last and the neighbours of the current one; -1 is a gap. */
  static List<Integer> numbers(int current, int total) {
    var shown = new TreeSet<Integer>();
    if (total <= 7) for (int n = 0; n < total; n++) shown.add(n);
    for (int n : new int[] {0, total - 1, current - 1, current, current + 1})
      if (n >= 0 && n < total) shown.add(n);
    var result = new ArrayList<Integer>();
    int previous = -1;
    for (int n : shown) {
      // A single hidden page is shown as a number; longer runs collapse into "…".
      if (n - previous == 2) result.add(previous + 1);
      else if (n - previous > 2) result.add(-1);
      result.add(n);
      previous = n;
    }
    return result;
  }

  /** Links to path?filters&page=n; blank filters and page 1 are left out of the URL. */
  public static IntFunction<String> links(String path, Map<String, String> filters) {
    return n -> {
      var url = UriComponentsBuilder.fromPath(path);
      filters.forEach(
          (name, value) -> {
            if (value != null && !value.isBlank()) url.queryParam(name, value);
          });
      if (n > 1) url.queryParam("page", n);
      return url.encode().build().toUriString();
    };
  }

  /** 0-based page from a 1-based "page" parameter; missing or invalid means the first page. */
  public static int index(String page) {
    try {
      return Math.max(1, Integer.parseInt(page.trim())) - 1;
    } catch (RuntimeException e) {
      return 0;
    }
  }
}
