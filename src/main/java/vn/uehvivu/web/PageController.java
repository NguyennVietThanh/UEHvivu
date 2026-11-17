package vn.uehvivu.web;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.uehvivu.config.SecurityConfig;
import vn.uehvivu.domain.*;
import vn.uehvivu.repository.*;
import vn.uehvivu.service.*;

@Controller
public class PageController {
  private final CatalogService catalog;
  private final BookingService booking;
  private final PasswordEncoder encoder;
  private final AccountService accounts;
  private final ContentService content;
  private final PhotoCredits photoCredits;
  private final ReviewService reviews;
  private final GuestBookingAccess guestAccess;
  private final EmailVerification verification;
  private final PasswordReset passwordReset;
  private static final Map<String, String> KINDS = Map.of("COMBO", "Combo", "TOUR", "Tour", "BUS", "Xe", "ROOM", "Phòng");

  @Value("${app.demo-payments}")
  boolean demoPayments;
  @Value("${app.support.zalo-url:}")
  String zaloUrl;

  public PageController(
      CatalogService c, BookingService b, PasswordEncoder e, AccountService a, ContentService t, PhotoCredits pc,
      ReviewService r,GuestBookingAccess guestAccess,EmailVerification verification,PasswordReset passwordReset) {
    catalog = c;
    booking = b;
    encoder = e;
    accounts = a;
    content = t;
    photoCredits = pc;
    reviews = r;
    this.guestAccess=guestAccess;
    this.verification=verification;
    this.passwordReset=passwordReset;
  }

  private static String siteBase() {
    return org.springframework.web.servlet.support.ServletUriComponentsBuilder.fromCurrentContextPath().toUriString();
  }

  @ModelAttribute
  public void common(Model m, jakarta.servlet.http.HttpServletRequest request,Principal principal) {
    if(principal!=null){
      var claimed=booking.claimVerifiedGuests(principal.getName(),guestAccess.verifiedIds(request.getSession()));
      guestAccess.revoke(request.getSession(),claimed);
    }
    m.addAttribute("navPath", request.getRequestURI());
    // Absolute URLs for link previews (Zalo, Facebook); behind the tunnel these follow the forwarded https host.
    m.addAttribute("siteUrl", org.springframework.web.servlet.support.ServletUriComponentsBuilder.fromCurrentContextPath().toUriString());
    m.addAttribute("pageUrl", org.springframework.web.servlet.support.ServletUriComponentsBuilder.fromCurrentRequest().toUriString());
    m.addAttribute("zaloSupportUrl",zaloUrl!=null && zaloUrl.matches("https://(?:www\\.)?zalo\\.me/[A-Za-z0-9_-]+") ? zaloUrl : "");
    m.addAttribute("demoPayments", demoPayments);
    m.addAttribute("today", LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")));
    m.addAttribute("destinations", catalog.destinationLabels());
    m.addAttribute(
        "regions",
        Map.of(
            "mien-bac", "Miền Bắc",
            "mien-trung", "Miền Trung",
            "tay-nguyen", "Tây Nguyên",
            "dong-nam-bo", "Miền Đông Nam Bộ",
            "tay-nam-bo", "Miền Tây Nam Bộ"));
    m.addAttribute("kinds", KINDS);
    // Star ratings on every card come from one grouped query rather than one per card.
    m.addAttribute("ratings", reviews.summaries());
  }

  @GetMapping("/")
  public String home(Model m) {
    m.addAttribute("jsonLd", StructuredData.organization((String) m.getAttribute("siteUrl")));
    m.addAttribute("featured", fullRows(catalog.search("COMBO", null, null).stream().limit(6).toList()));
    m.addAttribute("featuredTours", fullRows(catalog.search("TOUR", null, null).stream().limit(6).toList()));
    m.addAttribute("homeDestinations", catalog.destinations().stream().limit(6).toList());
    return "home";
  }

  /** Home grids show whole rows of three; a half-empty last row looks unfinished. */
  static <T> List<T> fullRows(List<T> items) {
    return items.size() < 3 ? items : items.subList(0, items.size() - items.size() % 3);
  }

  @GetMapping("/image-credits")
  public String imageCredits(Model m) {
    m.addAttribute("page", "image-credits");
    m.addAttribute("photos", photoCredits.all());
    return "content";
  }

  @GetMapping("/explore")
  public String explore(
      @RequestParam(required = false) String kind,
      @RequestParam(required = false) String destination,
      @RequestParam(required = false) String region,
      @RequestParam(required = false) String departure,
      @RequestParam(required = false) BigDecimal minPrice,
      @RequestParam(required = false) BigDecimal maxPrice,
      @RequestParam(required = false) LocalDate from,
      @RequestParam(required = false) LocalDate to,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) String page,
      Model m) {
    validateExplore(kind, destination, region, departure, minPrice, maxPrice, from, to, q);
    var result =
        catalog.catalogPage(
            kind,
            destination,
            region,
            departure,
            minPrice,
            maxPrice,
            q,
            from,
            to,
            PageNav.index(page),
            12);
    var filters = new LinkedHashMap<String, String>();
    filters.put("kind", kind);
    filters.put("destination", destination);
    filters.put("region", region);
    filters.put("departure", departure);
    filters.put("minPrice", minPrice == null ? null : minPrice.toPlainString());
    filters.put("maxPrice", maxPrice == null ? null : maxPrice.toPlainString());
    filters.put("from", from == null ? null : from.toString());
    filters.put("to", to == null ? null : to.toString());
    filters.put("q", q);
    m.addAttribute("offers", result.getContent());
    m.addAttribute("total", result.getTotalElements());
    m.addAttribute("nav", PageNav.of(result, "lựa chọn", PageNav.links("/explore", filters)));
    m.addAttribute("selectedKind", kind == null ? "" : kind);
    m.addAttribute("selectedDestination", destination == null ? "" : destination);
    m.addAttribute("selectedRegion", region == null ? "" : region);
    m.addAttribute("selectedDeparture", departure == null ? "" : departure);
    m.addAttribute("departures", catalog.activeDepartures());
    m.addAttribute("minPrice", minPrice);
    m.addAttribute("maxPrice", maxPrice);
    m.addAttribute("from", from);
    m.addAttribute("to", to);
    m.addAttribute("query", q == null ? "" : q);
    return "explore";
  }

  @GetMapping("/destinations/{destination}")
  public String destination(@PathVariable String destination) {
    if (!catalog.hasDestination(destination))
      throw new Problem(404, "Không có điểm đến");
    return "redirect:/explore?destination=" + destination;
  }

  @GetMapping("/offers/{id}")
  public String offer(@PathVariable Long id, Model m, Principal p, jakarta.servlet.http.HttpServletRequest request) {
    var offer = catalog.offer(id);
    // Staff also see hidden reviews, with a button to restore them.
    var offerReviews = reviews.forOffer(id, request.isUserInRole("ADMIN"));
    m.addAttribute("reviews", offerReviews);
    m.addAttribute(
        "jsonLd",
        StructuredData.product(
            offer, KINDS.get(offer.kind), (String) m.getAttribute("siteUrl"), (String) m.getAttribute("pageUrl"),
            new Display().discounted(offer.price, offer.discountPercent), rating(m, id), offerReviews));
    m.addAttribute("offer", offer);
    m.addAttribute("destination", catalog.destination(offer.destination).orElse(null));
    m.addAttribute("itinerary", catalog.itinerary(id));
    m.addAttribute("highlights", lines(offer.highlights));
    m.addAttribute("includes", lines(offer.includes));
    m.addAttribute("excludes", lines(offer.excludes));
    m.addAttribute("defaultDate", LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(3));
    m.addAttribute("ogImage", new Display().offerImage(offer.kind, offer.imageKey));
    m.addAttribute("ogDescription", offer.subtitle);
    if (p != null) m.addAttribute("customer", booking.account(p.getName()));
    return "detail";
  }

  @SuppressWarnings("unchecked")
  private static ReviewService.Summary rating(Model m, Long offerId) {
    return ((Map<Long, ReviewService.Summary>) m.getAttribute("ratings")).get(offerId);
  }

  private static List<String> lines(String value) {
    if (value == null || value.isBlank()) return List.of();
    return value.lines().map(String::trim).filter(s -> !s.isEmpty()).toList();
  }

  @GetMapping("/login")
  public String login(@RequestParam(required = false) String next, Model m) {
    m.addAttribute("next", SecurityConfig.isLocalPath(next) ? next : null);
    return "login";
  }

  @GetMapping("/register")
  public String register(@RequestParam(required = false) String next, Model m) {
    m.addAttribute("next", SecurityConfig.isLocalPath(next) ? next : null);
    return "register";
  }

  @PostMapping("/register")
  public String register(
      @RequestParam String fullName,
      @RequestParam String email,
      @RequestParam String password,
      @RequestParam(required = false) String confirmPassword,
      @RequestParam(required = false) String next,
      RedirectAttributes flash) {
    String retry = "redirect:" + SecurityConfig.withNext("/register", next);
    email = email.toLowerCase().trim();
    if (fullName.isBlank()
        || fullName.length() > 100
        || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
        || email.length() > 160
        || !AccountService.validPassword(password)) {
      flash.addFlashAttribute("error", "Nhập họ tên, email hợp lệ và mật khẩu từ 10 đến 72 ký tự.");
      return retry;
    }
    if (confirmPassword != null && !password.equals(confirmPassword)) {
      flash.addFlashAttribute("error", "Hai lần nhập mật khẩu không khớp.");
      return retry;
    }
    if (booking.accounts().findByEmail(email).isPresent()) {
      flash.addFlashAttribute("error", "Email đã được sử dụng.");
      return retry;
    }
    Account a = new Account();
    a.email = email;
    a.fullName = fullName.trim();
    a.password = encoder.encode(password);
    a.role = "CUSTOMER";
    try {
      booking.accounts().save(a);
    } catch (org.springframework.dao.DataIntegrityViolationException e) {
      flash.addFlashAttribute("error", "Email đã được sử dụng.");
      return retry;
    }
    if (verification.required()) {
      verification.start(email, siteBase());
      return "redirect:" + SecurityConfig.withNext("/login?checkEmail", next);
    }
    return "redirect:" + SecurityConfig.withNext("/login?registered", next);
  }

  @GetMapping("/forgot-password")
  public String forgotPassword(Model m) {
    m.addAttribute("resetAvailable", passwordReset.available());
    return "forgot-password";
  }

  /** Always the same answer, so the form cannot be used to find out who has an account. */
  @PostMapping("/forgot-password")
  public String forgotPassword(@RequestParam(required = false) String email) {
    passwordReset.request(email, siteBase());
    return "redirect:/forgot-password?sent";
  }

  @GetMapping("/reset-password")
  public String resetPassword(@RequestParam(required = false) String token, Model m) {
    m.addAttribute("token", token);
    m.addAttribute("linkValid", passwordReset.valid(token));
    return "reset-password";
  }

  @PostMapping("/reset-password")
  public String resetPassword(
      @RequestParam(required = false) String token, @RequestParam(required = false) String password,
      @RequestParam(required = false) String confirmPassword, RedirectAttributes flash) {
    try {
      passwordReset.complete(token, password, confirmPassword);
      return "redirect:/login?passwordReset";
    } catch (Problem e) {
      flash.addFlashAttribute("error", e.getMessage());
      return "redirect:" + org.springframework.web.util.UriComponentsBuilder.fromPath("/reset-password").queryParam("token", token).encode().toUriString();
    }
  }

  /** The link from the sign-up email. */
  @GetMapping("/verify-email")
  public String verifyEmail(@RequestParam(required = false) String token) {
    return verification.confirm(token) ? "redirect:/login?verified" : "redirect:/login?verifyFailed";
  }

  /** Same answer whether or not the email has an unconfirmed account, so it cannot be used to probe for accounts. */
  @PostMapping("/verify-email/resend")
  public String resendVerification(@RequestParam(required = false) String email) {
    verification.resend(email, siteBase());
    return "redirect:/login?resent";
  }

  @GetMapping("/account")
  public String account(Model m, Principal p) {
    m.addAttribute("account", accounts.find(p.getName()));
    return "account";
  }

  @PostMapping("/account/profile")
  public String profile(
      @RequestParam String fullName,
      @RequestParam(required = false) String phone,
      Principal p,
      RedirectAttributes flash) {
    try {
      accounts.updateProfile(p.getName(), fullName, phone);
      flash.addFlashAttribute("profileMessage", "Đã lưu hồ sơ.");
    } catch (Problem e) {
      flash.addFlashAttribute("profileError", e.getMessage());
    }
    return "redirect:/account";
  }

  @PostMapping("/account/password")
  public String password(
      @RequestParam String currentPassword,
      @RequestParam String newPassword,
      @RequestParam String confirmPassword,
      Principal p,
      jakarta.servlet.http.HttpServletRequest request,
      RedirectAttributes flash) {
    try {
      accounts.changePassword(p.getName(), currentPassword, newPassword, confirmPassword);
      // New session id after a credential change, like after login.
      request.changeSessionId();
      flash.addFlashAttribute("passwordMessage", "Đã đổi mật khẩu.");
    } catch (Problem e) {
      flash.addFlashAttribute("passwordError", e.getMessage());
    }
    return "redirect:/account";
  }

  @GetMapping("/cart")
  public String cart(Model m, Principal p) {
    if (p != null) m.addAttribute("customer", booking.account(p.getName()));
    return "cart";
  }

  @GetMapping("/bookings")
  public String bookings(
      @RequestParam(required = false) String page, Model m, Principal p) {
    var result = booking.mine(p.getName(), PageNav.index(page), 10);
    m.addAttribute("bookings", result.getContent());
    m.addAttribute("nav", PageNav.of(result, "đơn", PageNav.links("/bookings", Map.of())));
    return "bookings";
  }

  @GetMapping("/bookings/{id}")
  public String booking(@PathVariable Long id, Model m, Principal p) {
    var b = booking.owned(id, p.getName());
    if (b.status.equals("PENDING_PAYMENT") && !b.expiresAt.isAfter(booking.now()))
      b = booking.expire(id);
    m.addAttribute("booking", b);
    m.addAttribute("bankTransfer", booking.bankDetails(b));
    m.addAttribute("items", booking.items(id));
    m.addAttribute("travelers", booking.travelers(id));
    var passengerItems=booking.items(id);
    int adults=passengerItems.stream().mapToInt(i->i.guests-i.children).max().orElse(b.guests);
    int children=passengerItems.stream().mapToInt(i->i.children).max().orElse(0);
    int infants=passengerItems.stream().mapToInt(i->i.infants).max().orElse(0);
    m.addAttribute("travelerCounts","{\"ADULT\":"+adults+",\"CHILD\":"+children+",\"INFANT\":"+infants+"}");
    m.addAttribute("travelerTotal",adults+children+infants);
    m.addAttribute("history", booking.histories().findByBookingIdOrderByIdAsc(id));
    m.addAttribute("payments", booking.payments().findByBookingIdOrderByIdAsc(id));
    m.addAttribute("reviewSlots", reviews.slots(id, p.getName()));
    return "booking";
  }

  @GetMapping("/admin")
  public String admin(Model m) {
    // Tables are paged through the admin API; dashboard figures come from AdminModel.
    m.addAttribute("resources", catalog.resources().findAll());
    return "admin";
  }

  @GetMapping("/blog")
  public String blog(@RequestParam(required = false) String page, Model m) {
    var result = content.publishedPostPage(PageNav.index(page), 9);
    m.addAttribute("posts", result.getContent());
    m.addAttribute("nav", PageNav.of(result, "bài viết", PageNav.links("/blog", Map.of())));
    return "blog";
  }

  @GetMapping("/blog/{slug}")
  public String post(@PathVariable String slug, Model m) {
    var post = content.publishedPost(slug);
    m.addAttribute("post", post);
    m.addAttribute("blocks", ContentService.blocks(post.body));
    return "post";
  }

  @GetMapping("/faq")
  public String faq(Model m) {
    m.addAttribute("faqs", content.publishedFaqs());
    return "faq";
  }

  @GetMapping({"/about", "/policies", "/contact"})
  public String content(jakarta.servlet.http.HttpServletRequest req, Model m) {
    m.addAttribute("page", req.getRequestURI().substring(1));
    return "content";
  }

  private void validateExplore(
      String kind, String destination, String region, String departure,
      BigDecimal minPrice, BigDecimal maxPrice, LocalDate from, LocalDate to, String query) {
    if (kind != null && !kind.isBlank() && !Set.of("COMBO", "TOUR", "BUS", "ROOM").contains(kind))
      throw new Problem(400, "Loại dịch vụ không hợp lệ.");
    if (destination != null && !destination.isBlank() && !catalog.hasDestination(destination))
      throw new Problem(400, "Điểm đến không hợp lệ.");
    if (region != null && !region.isBlank()
        && !Set.of("mien-bac", "mien-trung", "tay-nguyen", "dong-nam-bo", "tay-nam-bo").contains(region))
      throw new Problem(400, "Vùng miền không hợp lệ.");
    if (departure != null && !departure.isBlank() && !catalog.activeDepartures().contains(departure))
      throw new Problem(400, "Điểm khởi hành không hợp lệ.");
    if (minPrice != null && minPrice.signum() < 0 || maxPrice != null && maxPrice.signum() < 0)
      throw new Problem(400, "Khoảng giá không được là số âm.");
    if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0)
      throw new Problem(400, "Giá từ không được lớn hơn giá đến.");
    if (from != null && to != null && from.isAfter(to))
      throw new Problem(400, "Ngày bắt đầu không được sau ngày kết thúc.");
    if (from != null && to != null && from.plusDays(365).isBefore(to))
      throw new Problem(400, "Khoảng ngày tìm kiếm tối đa 365 ngày.");
    if (query != null && query.length() > 100)
      throw new Problem(400, "Từ khóa tối đa 100 ký tự.");
  }
}
