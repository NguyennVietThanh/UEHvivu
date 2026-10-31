package vn.uehvivu.web;

import java.io.IOException;
import java.util.*;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** Licensed destination photos (static/images/destinations/credits.json) and their attribution. */
@Component
public class PhotoCredits {
  /** Which licensed photo each stock cover /images/{key}.jpg was resized from; other covers have no recorded source. */
  static final Map<String, String> COVER_SOURCES =
      Map.of(
          "cantho", "/images/destinations/cantho-3.jpg",
          "dalat", "/images/destinations/dalat-4.jpg",
          "danang", "/images/destinations/danang-4.jpg",
          "hagiang", "/images/destinations/hagiang-4.jpg",
          "halong", "/images/destinations/halong-2.jpg",
          "hue", "/images/destinations/hue-2.jpg",
          "nhatrang", "/images/destinations/nhatrang-5.jpg",
          "phuquoc", "/images/destinations/phuquoc-3.jpg",
          "quynhon", "/images/destinations/quynhon-3.jpg",
          "vungtau", "/images/destinations/vungtau-3.jpg");

  private static final Pattern TAKEN_BY = Pattern.compile("taken by ([^.\\n]+)");
  private final List<Map<String, Object>> photos;

  public PhotoCredits() throws IOException {
    try (var input = new ClassPathResource("static/images/destinations/credits.json").getInputStream()) {
      var raw =
          new com.fasterxml.jackson.databind.ObjectMapper()
              .readValue(input, new com.fasterxml.jackson.core.type.TypeReference<List<Map<String, Object>>>() {});
      photos = raw.stream().map(p -> { var c = new HashMap<>(p); c.put("artist", artist(p.get("artist"))); return Map.copyOf(c); }).toList();
    }
  }

  public List<Map<String, Object>> all() {
    return photos;
  }

  public Optional<Map<String, Object>> byUrl(String url) {
    return photos.stream().filter(p -> url.equals(p.get("url"))).findFirst();
  }

  /** Commons author fields hold wiki markup and notes; keep only the name to credit. */
  static String artist(Object raw) {
    String s = raw == null ? "" : raw.toString();
    var taken = TAKEN_BY.matcher(s);
    if (taken.find()) return taken.group(1).trim();
    return s.replaceAll("\\[\\S+\\s+([^\\]]+)]", "$1")
        .replaceAll("\\[([^\\]]+)]", "$1")
        .replace("(more photos)", "")
        .replaceAll("\\s+talk\\s*,.*$", "")
        .replaceAll("https?://\\S+", "")
        .replaceAll("\\s+", " ")
        .trim();
  }
}
