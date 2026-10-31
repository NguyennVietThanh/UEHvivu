package vn.uehvivu.config;

import jakarta.servlet.http.HttpServletRequest;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Slows down password guessing: 5 failed logins for one email from one address, or 20 from one
 * address, within 15 minutes block further attempts from that address until the window passes.
 * Kept in memory, so it resets on restart and covers a single application instance.
 */
@Component
public class LoginThrottle {
  static final Duration WINDOW = Duration.ofMinutes(15);
  static final int PER_ACCOUNT = 5;
  static final int PER_ADDRESS = 20;
  private static final int MAX_KEYS = 10_000;

  private final Map<String, List<Instant>> failures = new ConcurrentHashMap<>();

  private static String accountKey(HttpServletRequest request) {
    String email = Objects.toString(request.getParameter("username"), "").trim().toLowerCase();
    return request.getRemoteAddr() + "|" + email;
  }

  private static String addressKey(HttpServletRequest request) {
    return request.getRemoteAddr();
  }

  private int recent(String key, Instant now) {
    var list =
        failures.computeIfPresent(
            key,
            (k, times) -> {
              var kept = times.stream().filter(t -> t.isAfter(now.minus(WINDOW))).toList();
              return kept.isEmpty() ? null : new ArrayList<>(kept);
            });
    return list == null ? 0 : list.size();
  }

  public boolean blocked(HttpServletRequest request) {
    var now = Instant.now();
    return recent(accountKey(request), now) >= PER_ACCOUNT
        || recent(addressKey(request), now) >= PER_ADDRESS;
  }

  public void failed(HttpServletRequest request) {
    var now = Instant.now();
    if (failures.size() > MAX_KEYS) failures.keySet().forEach(key -> recent(key, now));
    for (var key : List.of(accountKey(request), addressKey(request)))
      failures.compute(
          key,
          (k, times) -> {
            var list = times == null ? new ArrayList<Instant>() : times;
            list.add(now);
            return list;
          });
  }

  public void succeeded(HttpServletRequest request) {
    failures.remove(accountKey(request));
  }
}
