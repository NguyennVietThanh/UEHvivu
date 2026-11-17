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
  @org.springframework.beans.factory.annotation.Autowired private GuestBookingAccess guestAccess;
  @org.springframework.beans.factory.annotation.Autowired private Captcha captcha;
  private final CatalogService catalog;
  private final BookingService booking;
  private final ContentService content;
  private final AdminLog log;

  public ApiController(CatalogService c, BookingService b, ContentService t, AdminLog l) {
    catalog = c;
    booking = b;
    content = t;
    log = l;
  }

  private String offerTitle(Long id) {
    return catalog.offers().findById(id).map(o -> o.title).orElse("#" + id);
  }

  private String resourceName(Long id) {
    return catalog.resources().findById(id).map(r -> r.name).orElse("#" + id);
  }

  /** What customers pay or see of an offer, read before an edit so the log can say what changed. */
  private record Terms(BigDecimal price, int discount, boolean active) {
    static Terms of(Offer o) {
      return new Terms(o.price, o.discountPercent, o.active);
    }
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
      String excludes,
      String operatorName,
      String pickupPoint,
      String dropoffPoint,
      String departureTime,
      String arrivalTime,
      String baggagePolicy) {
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
          o.excludes,
          o.operatorName,
          o.pickupPoint,
          o.dropoffPoint,
          o.departureTime,
          o.arrivalTime,
          o.baggagePolicy);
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
      LocalDateTime expiresAt,
      String viewUrl,
      String guestAccessCode) {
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
          b.expiresAt,
          b.accountId==null?"/guest/bookings/"+b.id:"/bookings/"+b.id,
          b.guestAccessCode);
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
    return catalog.previewQuote(selection);
  }

  @PostMapping("/bookings")
  public ResponseEntity<BookingView> create(@Valid @RequestBody CreateBooking input, Principal p,
      jakarta.servlet.http.HttpServletRequest request) {
    if(p==null){guestAccess.checkCreate(request);captcha.verify(request.getHeader("X-Captcha-Token"),request.getRemoteAddr());}
    var b = booking.create(input, p==null?null:p.getName());
    if(p==null)guestAccess.grant(request.getSession(),b.id,b.guestAccessCode);
    return ResponseEntity.created(java.net.URI.create("/api/v1/bookings/" + b.id))
        .body(BookingView.of(b));
  }

  @PostMapping("/cart-quotes")
  public CartQuote cartQuote(@Valid @RequestBody CartQuoteInput input) {
    return catalog.cartQuote(input);
  }

  @PostMapping("/bookings/cart")
  public ResponseEntity<BookingView> checkout(@Valid @RequestBody CartInput input, Principal p,
      jakarta.servlet.http.HttpServletRequest request) {
    if(p==null){guestAccess.checkCreate(request);captcha.verify(request.getHeader("X-Captcha-Token"),request.getRemoteAddr());}
    var b = booking.createCart(input, p==null?null:p.getName());
    if(p==null)guestAccess.grant(request.getSession(),b.id,b.guestAccessCode);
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
  public ResourceView createResource(@Valid @RequestBody ResourceInput input, Principal p) {
    var r = catalog.saveResource(null, input);
    log.record(p.getName(), "CATALOG", "Thêm tài nguyên “" + r.name + "”"
        + (r.kind.equals("ROOM") ? " · giá đêm " + AdminLog.money(r.nightlyPrice) : ""), "/admin#resources");
    return ResourceView.of(r);
  }

  @PutMapping("/admin/resources/{id}")
  public ResourceView updateResource(
      @PathVariable Long id, @Valid @RequestBody ResourceInput input, Principal p) {
    BigDecimal before = catalog.resources().findById(id).map(r -> r.nightlyPrice).orElse(null);
    var r = catalog.saveResource(id, input);
    boolean repriced = before != null && before.compareTo(r.nightlyPrice) != 0;
    log.record(p.getName(), repriced ? "PRICE" : "CATALOG", "Sửa tài nguyên “" + r.name + "”"
        + (repriced ? ": giá đêm " + AdminLog.money(before) + " → " + AdminLog.money(r.nightlyPrice) : ""), "/admin#resources");
    return ResourceView.of(r);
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
  public PostView addPost(@Valid @RequestBody PostInput input, Principal p) {
    var post = content.savePost(null, input);
    log.record(p.getName(), "CONTENT", "Thêm bài viết “" + post.title + "”" + (post.published ? "" : " (bản nháp)"),
        post.published ? "/blog/" + post.slug : null);
    return PostView.of(post);
  }

  @PutMapping("/admin/posts/{id}")
  public PostView updatePost(@PathVariable Long id, @Valid @RequestBody PostInput input, Principal p) {
    var post = content.savePost(id, input);
    log.record(p.getName(), "CONTENT", "Sửa bài viết “" + post.title + "”" + (post.published ? "" : " (bản nháp)"),
        post.published ? "/blog/" + post.slug : null);
    return PostView.of(post);
  }

  @DeleteMapping("/admin/posts/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deletePost(@PathVariable Long id, Principal p) {
    log.record(p.getName(), "CONTENT", "Xóa bài viết “" + content.deletePost(id).title + "”", null);
  }

  @GetMapping("/admin/faqs")
  public PageView<FaqView> faqs(
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "15") @Min(1) @Max(50) int size) {
    return PageView.of(content.faqPage(page, size), FaqView::of);
  }

  @PostMapping("/admin/faqs")
  @ResponseStatus(HttpStatus.CREATED)
  public FaqView addFaq(@Valid @RequestBody FaqInput input, Principal p) {
    var faq = content.saveFaq(null, input);
    log.record(p.getName(), "CONTENT", "Thêm câu hỏi thường gặp “" + faq.question + "”", "/faq");
    return FaqView.of(faq);
  }

  @PutMapping("/admin/faqs/{id}")
  public FaqView updateFaq(@PathVariable Long id, @Valid @RequestBody FaqInput input, Principal p) {
    var faq = content.saveFaq(id, input);
    log.record(p.getName(), "CONTENT", "Sửa câu hỏi thường gặp “" + faq.question + "”", "/faq");
    return FaqView.of(faq);
  }

  @DeleteMapping("/admin/faqs/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteFaq(@PathVariable Long id, Principal p) {
    log.record(p.getName(), "CONTENT", "Xóa câu hỏi thường gặp “" + content.deleteFaq(id).question + "”", null);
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
  public Map<String, Integer> setRoomRates(@Valid @RequestBody RoomRateInput input, Principal p) {
    int updated = catalog.setRoomRates(input);
    log.record(p.getName(), "PRICE",
        (input.price() == null ? "Bỏ giá riêng" : "Đặt giá " + AdminLog.money(input.price()) + "/đêm cho") + " phòng “"
            + resourceName(input.resourceId()) + "”, " + AdminLog.day(input.from()) + "–" + AdminLog.day(input.to())
            + " (" + updated + " đêm)", "/admin#inventory");
    return Map.of("updated", updated);
  }

  @PutMapping("/admin/stock-ranges")
  public Map<String, Integer> stockRange(@Valid @RequestBody StockRangeInput input, Principal p) {
    int updated = catalog.stockRange(input);
    log.record(p.getName(), "SCHEDULE",
        (input.capacity() == 0 ? "Đóng lịch" : "Mở lịch " + input.capacity() + " chỗ/ngày cho") + " “"
            + resourceName(input.resourceId()) + "”, " + AdminLog.day(input.from()) + "–" + AdminLog.day(input.to())
            + " (" + updated + " ngày)", "/admin#inventory");
    return Map.of("updated", updated);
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
    String before = booking.bookings().findById(id).map(b -> b.status).orElse(null);
    var b = booking.cancel(id, p.getName());
    // A customer cancelling their own booking is in its history; an administrator cancelling for them is logged too.
    if (!b.status.equals(before) && !Objects.equals(b.accountId,booking.account(p.getName()).id))
      log.record(p.getName(), "ORDER", "Hủy đơn " + b.reference + " thay khách"
          + (b.paymentStatus.equals("REFUND_REQUESTED") ? " · cần hoàn " + AdminLog.money(b.total) : ""), "/admin/bookings/" + id);
    return BookingView.of(b);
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
  public OfferView add(@Valid @RequestBody OfferInput input, Principal p) {
    var o = catalog.save(null, input);
    log.record(p.getName(), "CATALOG", "Thêm dịch vụ “" + o.title + "” · giá " + AdminLog.money(o.price)
        + (o.discountPercent > 0 ? " · giảm " + o.discountPercent + "%" : "") + (o.active ? "" : " · chưa mở bán"), "/offers/" + o.id);
    return OfferView.of(o);
  }

  @PutMapping("/admin/offers/{id}")
  public OfferView update(@PathVariable Long id, @Valid @RequestBody OfferInput input, Principal p) {
    var before = catalog.offers().findById(id).map(Terms::of).orElse(null);
    var o = catalog.save(id, input);
    var after = Terms.of(o);
    var changes = new ArrayList<String>();
    boolean repriced = false;
    if (before != null && before.price().compareTo(after.price()) != 0) {
      changes.add("giá " + AdminLog.money(before.price()) + " → " + AdminLog.money(after.price()));
      repriced = true;
    }
    if (before != null && before.discount() != after.discount()) {
      changes.add("giảm giá " + before.discount() + "% → " + after.discount() + "%");
      repriced = true;
    }
    if (before != null && before.active() != after.active()) changes.add(after.active() ? "mở bán" : "ngừng bán");
    log.record(p.getName(), repriced ? "PRICE" : "CATALOG",
        "Sửa dịch vụ “" + o.title + "”" + (changes.isEmpty() ? "" : ": " + String.join("; ", changes)), "/offers/" + o.id);
    return OfferView.of(o);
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
      @RequestBody @NotEmpty @Size(max = 12) List<@Valid ComponentInput> input,
      Principal p) {
    var parts = catalog.replaceComponents(id, input).stream().map(PartView::of).toList();
    log.record(p.getName(), "CATALOG", "Cập nhật thành phần dịch vụ “" + offerTitle(id) + "” (" + parts.size() + " phần)", "/offers/" + id);
    return parts;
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
      @RequestBody @Size(max = 30) List<@Valid ItineraryInput> input,
      Principal p) {
    var days = catalog.replaceItinerary(id, input).stream().map(ItineraryView::of).toList();
    log.record(p.getName(), "CATALOG", "Cập nhật lịch trình “" + offerTitle(id) + "” (" + days.size() + " ngày)", "/offers/" + id);
    return days;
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
  public Map<String, Object> stock(@Valid @RequestBody StockInput input, Principal p) {
    var s = catalog.stock(input);
    log.record(p.getName(), "SCHEDULE", "Đặt " + s.capacity + " chỗ cho “" + resourceName(input.resourceId()) + "” ngày "
        + AdminLog.day(input.date()), "/admin#inventory");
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
                        Objects.toString(emails.get(b.accountId),b.contactEmail),
                        b.requestKey.startsWith("sample-"),
                        b.createdAt));
  }

  @PostMapping("/admin/bookings/{id}/manual-payments")
  public BookingView manual(
      @PathVariable Long id, @Valid @RequestBody PaymentInput input, Principal p) {
    String before = booking.bookings().findById(id).map(b -> b.paymentStatus).orElse(null);
    var b = booking.pay(id, p.getName(), input, true);
    if (!b.paymentStatus.equals(before))
      log.record(p.getName(), "PAYMENT", (b.paymentStatus.equals("SUCCEEDED")
          ? "Xác nhận đã nhận " + AdminLog.money(b.total) + " cho đơn " : "Ghi nhận thanh toán thất bại cho đơn ") + b.reference,
          "/admin/bookings/" + id);
    return BookingView.of(b);
  }

  @PostMapping("/admin/bookings/{id}/refund-confirmations")
  public BookingView refund(@PathVariable Long id, Principal p) {
    var b = booking.refund(id, p.getName());
    log.record(p.getName(), "PAYMENT", "Ghi nhận đã hoàn " + AdminLog.money(b.total) + " cho đơn " + b.reference, "/admin/bookings/" + id);
    return BookingView.of(b);
  }

  @PostMapping("/admin/bookings/{id}/completions")
  public BookingView complete(@PathVariable Long id, Principal p) {
    var b = booking.complete(id, p.getName());
    log.record(p.getName(), "ORDER", "Hoàn tất đơn " + b.reference, "/admin/bookings/" + id);
    return BookingView.of(b);
  }
}
