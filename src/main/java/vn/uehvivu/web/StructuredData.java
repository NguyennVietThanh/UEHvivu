package vn.uehvivu.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.*;
import vn.uehvivu.domain.Offer;
import vn.uehvivu.service.ReviewService;

/** schema.org JSON-LD so search results can show a service's price and rating. */
final class StructuredData {
  private static final ObjectMapper JSON = new ObjectMapper();

  private StructuredData() {}

  static String organization(String siteUrl) {
    var org = new LinkedHashMap<String, Object>();
    org.put("@context", "https://schema.org");
    org.put("@type", "Organization");
    org.put("name", "UEHvivu");
    org.put("url", siteUrl + "/");
    org.put("logo", siteUrl + "/images/logo.svg");
    return write(org);
  }

  static String product(
      Offer o, String kind, String siteUrl, String pageUrl, BigDecimal price,
      ReviewService.Summary rating, List<ReviewService.ReviewView> reviews) {
    var product = new LinkedHashMap<String, Object>();
    product.put("@context", "https://schema.org");
    product.put("@type", "Product");
    product.put("name", o.title);
    product.put("description", o.description == null || o.description.isBlank() ? o.subtitle : o.description);
    product.put("image", List.of(siteUrl + new Display().offerImage(o.kind, o.imageKey)));
    product.put("sku", "UV" + o.id);
    product.put("category", kind);
    product.put("brand", Map.of("@type", "Brand", "name", "UEHvivu"));
    product.put(
        "offers",
        Map.of(
            "@type", "Offer",
            "url", pageUrl,
            "priceCurrency", "VND",
            "price", price.stripTrailingZeros().toPlainString(),
            "availability", "https://schema.org/InStock"));
    if (rating != null) {
      product.put(
          "aggregateRating",
          Map.of(
              "@type", "AggregateRating",
              "ratingValue", rating.ratingValue(),
              "reviewCount", rating.count(),
              "bestRating", 5,
              "worstRating", 1));
      product.put(
          "review",
          reviews.stream()
              .filter(r -> !r.hidden())
              .limit(5)
              .map(
                  r -> {
                    var review = new LinkedHashMap<String, Object>();
                    review.put("@type", "Review");
                    review.put("reviewRating", Map.of("@type", "Rating", "ratingValue", r.rating(), "bestRating", 5));
                    review.put("author", Map.of("@type", "Person", "name", r.author()));
                    review.put("datePublished", r.date().toString());
                    if (!r.body().isBlank()) review.put("reviewBody", r.body());
                    return review;
                  })
              .toList());
    }
    return write(product);
  }

  /** Text that lands inside a script element must not be able to close it ("</script>" in a title). */
  private static String write(Object value) {
    try {
      return JSON.writeValueAsString(value).replace("</", "<\\/");
    } catch (JsonProcessingException e) {
      throw new IllegalStateException(e);
    }
  }
}
