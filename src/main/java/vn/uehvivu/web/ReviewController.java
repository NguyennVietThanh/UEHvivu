package vn.uehvivu.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.uehvivu.service.ReviewService;

@RestController
@RequestMapping("/api/v1")
public class ReviewController {
  private final ReviewService reviews;

  public ReviewController(ReviewService reviews) {
    this.reviews = reviews;
  }

  public record ReviewInput(
      @NotNull Long bookingId, @NotNull Long offerId, @Min(1) @Max(5) int rating, @Size(max = 1000) String body) {}

  public record Visibility(boolean hidden) {}

  /** Under /account so only signed-in customers reach it; the service checks the booking is theirs and over. */
  @PostMapping("/account/reviews")
  public ReviewService.Slot save(Principal p, @Valid @RequestBody ReviewInput in) {
    return reviews.save(p.getName(), in.bookingId(), in.offerId(), in.rating(), in.body());
  }

  @PatchMapping("/admin/reviews/{id}")
  public Map<String, Boolean> visibility(@PathVariable long id, @RequestBody Visibility in, Principal p) {
    reviews.setHidden(id, in.hidden(), p.getName());
    return Map.of("hidden", in.hidden());
  }
}
