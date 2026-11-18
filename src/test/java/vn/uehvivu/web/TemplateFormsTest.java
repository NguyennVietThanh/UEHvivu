package vn.uehvivu.web;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * A POST form must use th:action so Thymeleaf adds the CSRF field; with a plain action the browser's post is
 * refused (403) while MockMvc tests, which add the token themselves, still pass. That is how order lookup broke.
 */
class TemplateFormsTest {
  @Test void everyPostFormCarriesTheCsrfField() throws Exception {
    var form = Pattern.compile("<form\\b[^>]*>", Pattern.CASE_INSENSITIVE);
    var missing = new StringBuilder();
    int checked = 0;
    try (var files = Files.list(Path.of("src/main/resources/templates"))) {
      for (Path file : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".html"))::iterator) {
        var m = form.matcher(Files.readString(file));
        while (m.find()) {
          String tag = m.group();
          if (!tag.toLowerCase().contains("method=\"post\"")) continue;
          checked++;
          if (!tag.contains("th:action")) missing.append(file.getFileName()).append(": ").append(tag).append('\n');
        }
      }
    }
    assertTrue(checked > 5, "the templates were found");
    assertEquals("", missing.toString(), "POST forms without th:action (no CSRF field):\n" + missing);
  }
}
