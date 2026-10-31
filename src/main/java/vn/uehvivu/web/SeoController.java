package vn.uehvivu.web;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** robots.txt and sitemap.xml for search engines; URLs follow the host the site is reached on (e.g. the tunnel). */
@RestController
public class SeoController {
  private final JdbcTemplate db;

  public SeoController(JdbcTemplate db) {
    this.db = db;
  }

  private static String site() {
    return ServletUriComponentsBuilder.fromCurrentContextPath().toUriString();
  }

  @GetMapping(value = "/robots.txt", produces = "text/plain;charset=UTF-8")
  public String robots() {
    return """
        User-agent: *
        Disallow: /admin
        Disallow: /account
        Disallow: /bookings
        Disallow: /cart
        Disallow: /api/

        Sitemap: %s/sitemap.xml
        """.formatted(site());
  }

  @GetMapping(value = "/sitemap.xml", produces = "application/xml;charset=UTF-8")
  public String sitemap() {
    String site = site();
    var urls = new ArrayList<String[]>();
    for (String path :
        List.of("/", "/explore", "/explore?kind=COMBO", "/explore?kind=TOUR", "/explore?kind=BUS",
            "/explore?kind=ROOM", "/blog", "/faq", "/about", "/policies", "/contact"))
      urls.add(new String[] {path, null});
    db.query("SELECT id FROM offers WHERE active=1 ORDER BY id", rs -> {
      urls.add(new String[] {"/offers/" + rs.getLong(1), null});
    });
    db.query("SELECT slug, updated_at FROM posts WHERE published=1 ORDER BY id", rs -> {
      urls.add(new String[] {"/blog/" + rs.getString(1), rs.getTimestamp(2).toLocalDateTime().toLocalDate().toString()});
    });
    var xml = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
    for (var url : urls) {
      xml.append("  <url><loc>").append(escape(site + url[0])).append("</loc>");
      if (url[1] != null) xml.append("<lastmod>").append(url[1]).append("</lastmod>");
      xml.append("</url>\n");
    }
    return xml.append("</urlset>\n").toString();
  }

  private static String escape(String s) {
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
  }
}
