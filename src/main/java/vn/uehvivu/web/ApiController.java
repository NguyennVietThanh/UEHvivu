package vn.uehvivu.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.security.Principal;
import java.time.*;
import java.util.*;
import java.util.function.Function;
import org.springframework.http.*;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import vn.uehvivu.domain.*;
import vn.uehvivu.service.*;
import vn.uehvivu.web.Dtos.*;

@RestController
@RequestMapping("/api/v1")
@Validated
public class ApiController {
  private final CatalogService catalog;
  private final BookingService booking;
  private final ContentService content;

  public ApiController(CatalogService c, BookingService b, ContentService t) {
    catalog = c;
    booking = b;
    content = t;
  }

  public record OfferView(
      Long id,
      String title,
      String kind,
      String destination,
      String subtitle,
      String description,
      BigDecimal price,
      int nights,
      int discountPercent,
      boolean active,
      int childPercent,
      int infantPercent,
      String departure,
      String transport,
      String badge,
      String highlights,
      String includes,
      String excludes) {
    static OfferView of(Offer o) {
      return new OfferView(
          o.id,
          o.title,
          o.kind,
          o.destination,
          o.subtitle,
          o.description,
          o.price,
          o.nights,
          o.discountPercent,
          o.active,
          o.childPercent,
          o.infantPercent,
          o.departure,
          o.transport,
          o.badge,
          o.highlights,
          o.includes,
          o.excludes);
    }
  }

  public record BookingView(
      Long id,
      String reference,
      String title,
      LocalDate date,
      int guests,
      int rooms,
      int nights,
      BigDecimal total,
      String status,
      String paymentStatus,
      LocalDateTime expiresAt) {
    static BookingView of(Booking b) {
      return new BookingView(
          b.id,
          b.reference,
          b.offerTitle,
          b.startDate,
          b.guests,
          b.rooms,
          b.nights,
          b.total,
          b.status,
          b.paymentStatus,
          b.expiresAt);
    }
  }

  @GetMapping("/offers")
  public Map<String, Object> offers(
      @RequestParam(required = false) String kind,
      @RequestParam(required = false) String destination,
      @RequestParam(required = false) String q,
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "12") @Min(1) @Max(50) int size) {
    var result = catalog.searchPage(kind, destination, q, page, size);
    return Map.of(
        "items",
        result.getContent().stream().map(OfferView::of).toList(),
        "total",
        result.getTotalElements(),
        "page",
        result.getNumber());
  }

  @GetMapping("/offers/{id}")
  public OfferView offer(@PathVariable Long id) {
    return OfferView.of(catalog.offer(id));
  }

  @PostMapping("/quotes")
  public Quote quote(@Valid @RequestBody Selection selection) {
    return catalog.quote(selection);
  }

  @PostMapping("/bookings")
  public ResponseEntity<BookingView> create(@Valid @RequestBody CreateBooking input, Principal p) {
    var b = booking.create(input, p.getName());
    return ResponseEntity.created(java.net.URI.create("/api/v1/bookings/" + b.id))
        .body(BookingView.of(b));
  }

  @PostMapping("/cart-quotes")
  public CartQuote cartQuote(@Valid @RequestBody CartQuoteInput input) {
    return catalog.cartQuote(input);
  }

  @PostMapping("/bookings/cart")
  public ResponseEntity<BookingView> checkout(@Valid @RequestBody CartInput input, Principal p) {
    var b = booking.createCart(input, p.getName());
    return ResponseEntity.created(java.net.URI.create("/api/v1/bookings/" + b.id))
        .body(BookingView.of(b));
  }

  public record ItemView(
      Long id,
      String title,
      LocalDate date,
      LocalDate endDate,
      int guests,
      int children,
      int infants,
      int rooms,
      int nights,
      BigDecimal total,
      String priceSnapshot) {}

  @GetMapping("/bookings/{id}/items")
  public List<ItemView> items(@PathVariable Long id, Principal p) {
    booking.owned(id, p.getName());
    return booking.items(id).stream()
        .map(
            i ->
                new ItemView(
                    i.id,
                    i.title,
                    i.startDate,
                    i.endDate,
                    i.guests,
                    i.children,
                    i.infants,
                    i.rooms,
                    i.nights,
                    i.total,
                    i.priceSnapshot))
        .toList();
  }

  public record ResourceView(
      Long id,
      String name,
      String kind,
      String destination,
      int capacityPerUnit,
      BigDecimal nightlyPrice) {
    static ResourceView of(Resource r) {
      return new ResourceView(
          r.id, r.name, r.kind, r.destination, r.capacityPerUnit, r.nightlyPrice);
    }
  }

  @PostMapping("/admin/resources")
  @ResponseStatus(HttpStatus.CREATED)
  public ResourceView createResource(@Valid @RequestBody ResourceInput input) {
    return ResourceView.of(catalog.saveResource(null, input));
  }

  @PutMapping("/admin/resources/{id}")
  public ResourceView updateResource(
      @PathVariable Long id, @Valid @RequestBody ResourceInput input) {
    return ResourceView.of(catalog.saveResource(id, input));
  }

  public record PostView(
      Long id,
      String slug,
      String title,
      String summary,
      String body,
      String imageKey,
      boolean published,
      LocalDateTime publishedAt,
      LocalDateTime updatedAt) {
    static PostView of(Post p) {
      return new PostView(
          p.id, p.slug, p.title, p.summary, p.body, p.imageKey, p.published, p.publishedAt,
          p.updatedAt);
    }
  }

  public record FaqView(Long id, String question, String answer, int sortOrder, boolean published) {
    static FaqView of(Faq f) {
      return new FaqView(f.id, f.question, f.answer, f.sortOrder, f.published);
    }
  }

  @GetMapping("/admin/posts")
  public PageView<PostView> posts(
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "15") @Min(1) @Max(50) int size) {
    return PageView.of(content.postPage(page, size), PostView::of);
  }

  @PostMapping("/admin/posts")
  @ResponseStatus(HttpStatus.CREATED)
  public PostView addPost(@Valid @RequestBody PostInput input) {
    return PostView.of(content.savePost(null, input));
  }

  @PutMapping("/admin/posts/{id}")
  public PostView updatePost(@PathVariable Long id, @Valid @RequestBody PostInput input) {
    return PostView.of(content.savePost(id, input));
  }

  @DeleteMapping("/admin/posts/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deletePost(@PathVariable Long id) {
    content.deletePost(id);
  }

  @GetMapping("/admin/faqs")
  public PageView<FaqView> faqs(
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "15") @Min(1) @Max(50) int size) {
    return PageView.of(content.faqPage(page, size), FaqView::of);
  }

  @PostMapping("/admin/faqs")
  @ResponseStatus(HttpStatus.CREATED)
  public FaqView addFaq(@Valid @RequestBody FaqInput input) {
    return FaqView.of(content.saveFaq(null, input));
  }

  @PutMapping("/admin/faqs/{id}")
  public FaqView updateFaq(@PathVariable Long id, @Valid @RequestBody FaqInput input) {
    return FaqView.of(content.saveFaq(id, input));
  }

  @DeleteMapping("/admin/faqs/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteFaq(@PathVariable Long id) {
    content.deleteFaq(id);
  }

  public record RoomRateView(LocalDate date, BigDecimal price) {}

  @GetMapping("/admin/room-rates")
  public PageView<RoomRateView> roomRates(
      @RequestParam Long resourceId,
      @RequestParam LocalDate from,
      @RequestParam LocalDate to,
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "15") @Min(1) @Max(50) int size) {
    return PageView.of(
        catalog.roomRatePage(resourceId, from, to, page, size),
        r -> new RoomRateView(r.rateDate, r.price));
  }

  @PutMapping("/admin/room-rates")
  public Map<String, Integer> setRoomRates(@Valid @RequestBody RoomRateInput input) {
    return Map.of("updated", catalog.setRoomRates(input));
  }

  @PutMapping("/admin/stock-ranges")
  public Map<String, Integer> stockRange(@Valid @RequestBody StockRangeInput input) {
    return Map.of("updated", catalog.stockRange(input));
  }

  @GetMapping("/bookings")
  public List<BookingView> mine(Principal p) {
    return booking
        .bookings()
        .findByAccountIdOrderByCreatedAtDesc(booking.account(p.getName()).id)
        .stream()
        .map(BookingView::of)
        .toList();
  }

  @GetMapping("/bookings/{id}")
  public BookingView detail(@PathVariable Long id, Principal p) {
    return BookingView.of(booking.owned(id, p.getName()));
  }

  @PostMapping("/bookings/{id}/transfer-reports")
  public BookingView transferReport(@PathVariable Long id,Principal p){
    return BookingView.of(booking.reportTransfer(id,p.getName()));
  }

  @PutMapping("/bookings/{id}/travelers")
  public java.util.List<vn.uehvivu.domain.BookingTraveler> updateTravelers(@PathVariable Long id,@Valid @RequestBody TravelerUpdate input,Principal p){
    return booking.updateTravelers(id,p.getName(),input.travelers());
  }

  @PostMapping("/bookings/{id}/cancellations")
  public BookingView cancel(@PathVariable Long id, Principal p) {
    return BookingView.of(booking.cancel(id, p.getName()));
  }

  @PostMapping("/bookings/{id}/simulated-payments")
  public BookingView pay(
      @PathVariable Long id, @Valid @RequestBody PaymentInput input, Principal p) {
    return BookingView.of(booking.pay(id, p.getName(), input, false));
  }

  @GetMapping("/admin/offers")
  public PageView<OfferView> adminOffers(
      @RequestParam(required = false) @Size(max = 100) String q,
      @RequestParam(required = false) @Pattern(regexp = "COMBO|TOUR|BUS|ROOM") String kind,
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "15") @Min(1) @Max(50) int size) {
    return PageView.of(catalog.offerPage(kind, q, page, size), OfferView::of);
  }

  @PostMapping("/admin/offers")
  @ResponseStatus(HttpStatus.CREATED)
  public OfferView add(@Valid @RequestBody OfferInput input) {
    return OfferView.of(catalog.save(null, input));
  }

  @PutMapping("/admin/offers/{id}")
  public OfferView update(@PathVariable Long id, @Valid @RequestBody OfferInput input) {
    return OfferView.of(catalog.save(id, input));
  }

  public record PartView(Long resourceId, int dayOffset, int durationDays, String basis) {
    static PartView of(Component c) {
      return new PartView(c.resourceId, c.dayOffset, c.durationDays, c.basis);
    }
  }

  @GetMapping("/admin/offers/{id}/components")
  public List<PartView> components(@PathVariable Long id) {
    return catalog.components().findByOfferIdOrderByIdAsc(id).stream().map(PartView::of).toList();
  }

  @PutMapping("/admin/offers/{id}/components")
  public List<PartView> components(
      @PathVariable Long id,
      @RequestBody @NotEmpty @Size(max = 12) List<@Valid ComponentInput> input) {
    return catalog.replaceComponents(id, input).stream().map(PartView::of).toList();
  }

  public record ItineraryView(Long id, int dayNo, String title, String meals, String body) {
    static ItineraryView of(ItineraryDay day) {
      return new ItineraryView(day.id, day.dayNo, day.title, day.meals, day.body);
    }
  }

  @GetMapping("/admin/offers/{id}/itinerary")
  public List<ItineraryView> itinerary(@PathVariable Long id) {
    catalog.offers().findById(id).orElseThrow(() -> new Problem(404, "Không tìm thấy dịch vụ"));
    return catalog.itinerary(id).stream().map(ItineraryView::of).toList();
  }

  @PutMapping("/admin/offers/{id}/itinerary")
  public List<ItineraryView> itinerary(
      @PathVariable Long id,
      @RequestBody @Size(max = 30) List<@Valid ItineraryInput> input) {
    return catalog.replaceItinerary(id, input).stream().map(ItineraryView::of).toList();
  }

  @GetMapping("/admin/resources")
  public PageView<ResourceView> resources(
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "15") @Min(1) @Max(50) int size) {
    return PageView.of(catalog.resourcePage(page, size), ResourceView::of);
  }

  /** Every resource, for drop-downs in the admin forms (a short, configuration-sized list). */
  @GetMapping("/admin/resources/all")
  public List<ResourceView> allResources() {
    return catalog.resources().findAll().stream().map(ResourceView::of).toList();
  }

  @GetMapping("/admin/stocks")
  public List<Map<String, Object>> stocks(
      @RequestParam LocalDate from, @RequestParam LocalDate to) {
    if (to.isBefore(from) || to.isAfter(from.plusDays(31)))
      throw new Problem(400, "Chọn khoảng tối đa 31 ngày");
    return catalog.stocks().findByServiceDateBetweenOrderByServiceDateAsc(from, to).stream()
        .map(
            s ->
                Map.<String, Object>of(
                    "id",
                    s.id,
                    "resourceId",
                    s.resourceId,
                    "date",
                    s.serviceDate,
                    "capacity",
                    s.capacity,
                    "reserved",
                    s.reserved))
        .toList();
  }

  @PutMapping("/admin/stocks")
  public Map<String, Object> stock(@Valid @RequestBody StockInput input) {
    var s = catalog.stock(input);
    return Map.of("id", s.id, "capacity", s.capacity, "reserved", s.reserved);
  }

  public record AdminBookingView(
      Long id,
      String reference,
      String title,
      LocalDate date,
      BigDecimal total,
      String status,
      String paymentStatus,
      String contactName,
      String phone,
      String email,
      boolean sample,
      LocalDateTime createdAt) {}

  /** One page of a list: page is 0-based; a page past the end is answered with the last page. */
  public record PageView<T>(List<T> items, int page, int size, long totalItems, int totalPages) {
    static <S, T> PageView<T> of(org.springframework.data.domain.Page<S> page, Function<S, T> map) {
      return new PageView<>(
          page.getContent().stream().map(map).toList(),
          page.getNumber(),
          page.getSize(),
          page.getTotalElements(),
          page.getTotalPages());
    }
  }

  @GetMapping("/admin/bookings")
  public PageView<AdminBookingView> all(
      @RequestParam(required = false) @Size(max = 100) String q,
      @RequestParam(required = false)
          @Pattern(regexp = "PENDING_PAYMENT|CONFIRMED|EXPIRED|CANCELLED|COMPLETED")
          String status,
      @RequestParam(required = false)
          @Pattern(regexp = "PENDING|AWAITING_REVIEW|SUCCEEDED|FAILED|REFUND_REQUESTED|REFUNDED")
          String payment,
      @RequestParam(required = false) LocalDate from,
      @RequestParam(required = false) LocalDate to,
      @RequestParam(defaultValue = "false") boolean samples,
      @RequestParam(defaultValue = "created") @Pattern(regexp = "created|start") String sort,
      @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int page,
      @RequestParam(defaultValue = "15") @Min(1) @Max(50) int size) {
    var result =
        booking.search(
            new BookingFilter(q, status, payment, from, to, samples, sort.equals("start")),
            page,
            size);
    var emails = booking.emails(result.getContent().stream().map(b -> b.accountId).toList());
    return PageView.of(
        result,
        b ->
            new AdminBookingView(
                        b.id,
                        b.reference,
                        b.offerTitle,
                        b.startDate,
                        b.total,
                        b.status,
                        b.paymentStatus,
                        b.contactName,
                        b.phone,
                        emails.get(b.accountId),
                        b.requestKey.startsWith("sample-"),
                        b.createdAt));
  }

  @PostMapping("/admin/bookings/{id}/manual-payments")
  public BookingView manual(
      @PathVariable Long id, @Valid @RequestBody PaymentInput input, Principal p) {
    return BookingView.of(booking.pay(id, p.getName(), input, true));
  }

  @PostMapping("/admin/bookings/{id}/refund-confirmations")
  public BookingView refund(@PathVariable Long id, Principal p) {
    return BookingView.of(booking.refund(id, p.getName()));
  }

  @PostMapping("/admin/bookings/{id}/completions")
  public BookingView complete(@PathVariable Long id, Principal p) {
    return BookingView.of(booking.complete(id, p.getName()));
  }
}
