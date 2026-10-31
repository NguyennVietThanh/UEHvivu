package vn.uehvivu.service;

import java.util.function.IntFunction;
import org.springframework.data.domain.Page;

/** Database paging shared by list pages and admin tables. */
public final class Pages {
  private Pages() {}

  /**
   * Runs the query for a 0-based page. A negative page means the first one; a page past the end
   * returns the last page, so an old or edited link still shows data instead of an empty list.
   */
  public static <T> Page<T> clamped(int page, IntFunction<Page<T>> query) {
    var result = query.apply(Math.max(0, page));
    return result.getTotalPages() > 0 && result.getNumber() >= result.getTotalPages()
        ? query.apply(result.getTotalPages() - 1)
        : result;
  }
}
