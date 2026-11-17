package vn.uehvivu.service;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** The staff action log: who changed prices, schedules, payments, orders or accounts, and when. Entries are only ever added. */
@Service
public class AdminLog {
  /** Areas in the order the log filter lists them. */
  public static final Map<String, String> AREAS = areas();

  private static Map<String, String> areas() {
    var m = new LinkedHashMap<String, String>();
    m.put("ORDER", "Đơn hàng");
    m.put("PAYMENT", "Thanh toán");
    m.put("PRICE", "Giá bán");
    m.put("SCHEDULE", "Lịch & tồn chỗ");
    m.put("CATALOG", "Dịch vụ");
    m.put("CONTENT", "Nội dung");
    m.put("CUSTOMER", "Khách hàng");
    m.put("STAFF", "Nhân viên");
    m.put("REVIEW", "Đánh giá");
    m.put("CHAT", "Chat");
    m.put("EXPORT", "Xuất dữ liệu");
    return Collections.unmodifiableMap(m);
  }

  public record Entry(long id, String actor, String area, String summary, String link, LocalDateTime createdAt) {
    public String areaLabel() {
      return AREAS.getOrDefault(area, area);
    }
  }

  private final JdbcTemplate db;

  public AdminLog(JdbcTemplate db) {
    this.db = db;
  }

  /** link is the staff page of the changed thing, or null. */
  public void record(String actor, String area, String summary, String link) {
    if (!AREAS.containsKey(area)) throw new IllegalArgumentException("Unknown log area " + area);
    String text = summary.length() > 500 ? summary.substring(0, 499) + "…" : summary;
    db.update(
        "INSERT INTO admin_actions(actor_email,area,summary,link,created_at) VALUES(?,?,?,?,?)",
        actor, area, text, link, LocalDateTime.now(ZoneOffset.UTC));
  }

  /** Newest first; a blank actor or area means everyone or every area. */
  public Page<Entry> page(String actor, String area, int page, int size) {
    String who = actor == null ? "" : actor, what = area == null ? "" : area;
    String from = " FROM admin_actions WHERE (?='' OR actor_email=?) AND (?='' OR area=?)";
    Long total = db.queryForObject("SELECT COUNT(*)" + from, Long.class, who, who, what, what);
    long count = total == null ? 0 : total;
    int last = (int) Math.max(0, (count - 1) / size), current = Math.min(page, last);
    var rows =
        db.query(
            "SELECT id, actor_email, area, summary, link, created_at" + from
                + " ORDER BY id DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",
            (rs, n) ->
                new Entry(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5),
                    rs.getTimestamp(6).toLocalDateTime()),
            who, who, what, what, current * size, size);
    return new PageImpl<>(rows, PageRequest.of(current, size), count);
  }

  /** Everyone with at least one entry, for the filter. */
  public List<String> actors() {
    return db.queryForList("SELECT DISTINCT actor_email FROM admin_actions ORDER BY actor_email", String.class);
  }

  public static String money(BigDecimal amount) {
    return Format.vnd(amount);
  }

  public static String day(LocalDate date) {
    return Format.day(date);
  }
}
