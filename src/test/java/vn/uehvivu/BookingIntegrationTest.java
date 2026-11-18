package vn.uehvivu;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import vn.uehvivu.domain.*;
import vn.uehvivu.repository.*;
import vn.uehvivu.service.*;
import vn.uehvivu.web.Dtos.*;

@org.springframework.test.context.TestExecutionListeners(
    listeners =
        org.springframework.test.context.support.DependencyInjectionTestExecutionListener.class,
    mergeMode = org.springframework.test.context.TestExecutionListeners.MergeMode.REPLACE_DEFAULTS)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BookingIntegrationTest {
  @Autowired BookingService service;
  @Autowired CatalogService catalog;
  @Autowired MockMvc mvc;
  @Autowired com.fasterxml.jackson.databind.ObjectMapper json;
  @Autowired org.springframework.security.crypto.password.PasswordEncoder encoder;
  @Autowired ContentService content;
  Account customer;
  @Test void canBookWithoutNamesAndAddThemLater() throws Exception {
    var b=service.create(new CreateBooking(offer.id,day,2,1,"Đại diện","0901234567",UUID.randomUUID().toString(),null,0,0,List.of()),customer.email);
    assertTrue(service.travelers(b.id).isEmpty());
    mvc.perform(put("/api/v1/bookings/"+b.id+"/travelers").with(user(customer.email)).with(csrf()).contentType("application/json").content("{\"travelers\":[{\"fullName\":\"Nguyễn An\",\"ageGroup\":\"ADULT\"}]}" )).andExpect(status().isOk());
    assertEquals(1,service.travelers(b.id).size());
    mvc.perform(put("/api/v1/bookings/"+b.id+"/travelers").with(user(customer.email)).contentType("application/json").content("{\"travelers\":[]}")).andExpect(status().isForbidden());
    assertThrows(Problem.class,()->service.updateTravelers(b.id,customer.email,adults(3)));
    assertEquals(1,service.travelers(b.id).size());
    service.updateTravelers(b.id,customer.email,adults(2));
    assertEquals(2,service.travelers(b.id).size());
    mvc.perform(get("/bookings/"+b.id).with(user(customer.email))).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("Bổ sung hoặc sửa danh sách")));
    service.cancel(b.id,customer.email);
    assertThrows(Problem.class,()->service.updateTravelers(b.id,customer.email,List.of()));
  }
  @Test void transferReportRequiresOwnerAndDoesNotConfirmPayment() throws Exception {
    var config=new BankTransfer("VCB","123456789","TEST ACCOUNT");
    var previous=org.springframework.test.util.ReflectionTestUtils.getField(service,"bankTransfer");
    org.springframework.test.util.ReflectionTestUtils.setField(service,"bankTransfer",config);
    try {
      var b=service.create(input(offer.id,1,UUID.randomUUID().toString()),customer.email);
      String path="/api/v1/bookings/"+b.id+"/transfer-reports";
      mvc.perform(post(path).with(user(customer.email))).andExpect(status().isForbidden());
      var updated=service.reportTransfer(b.id,customer.email);
      assertEquals("AWAITING_REVIEW",updated.paymentStatus);
      assertEquals("PENDING_PAYMENT",updated.status);
      int count=service.histories().findByBookingIdOrderByIdAsc(b.id).size();
      service.reportTransfer(b.id,customer.email);
      assertEquals(count,service.histories().findByBookingIdOrderByIdAsc(b.id).size());
      assertTrue(service.payments().findByBookingIdOrderByIdAsc(b.id).isEmpty());
      mvc.perform(get("/bookings/"+b.id).with(user(customer.email))).andExpect(status().isOk());
      service.cancel(b.id,customer.email);
      assertThrows(Problem.class,()->service.reportTransfer(b.id,customer.email));
    } finally {org.springframework.test.util.ReflectionTestUtils.setField(service,"bankTransfer",previous);}
  }
  Offer offer;
  Resource resource;
  Stock stock;
  LocalDate day = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(20);

  @BeforeEach
  void setup() {
    customer = new Account();
    customer.email = UUID.randomUUID() + "@test.vn";
    customer.fullName = "Người kiểm thử";
    customer.password = "unused";
    customer.role = "CUSTOMER";
    service.accounts().save(customer);
    resource = new Resource();
    resource.name = "Test tour";
    resource.kind = "TOUR";
    resource.destination = "dalat";
    resource.capacityPerUnit = 1;
    resource.nightlyPrice = BigDecimal.ZERO;
    catalog.resources().save(resource);
    offer = new Offer();
    offer.title = "Test offer";
    offer.kind = "TOUR";
    offer.destination = "dalat";
    offer.description = "Test service";
    offer.subtitle = "Test";
    offer.imageKey = "dalat";
    offer.price = BigDecimal.valueOf(100000);
    catalog.offers().save(offer);
    Component p = new Component();
    p.offerId = offer.id;
    p.resourceId = resource.id;
    p.basis = "GUEST";
    p.durationDays = 1;
    catalog.components().save(p);
    stock = new Stock();
    stock.resourceId = resource.id;
    stock.serviceDate = day;
    stock.capacity = 3;
    catalog.stocks().save(stock);
  }

  @Test
  void guestLookupMatchesThePhoneWhicheverWayItIsWritten() {
    var withCountryCode = service.createCart(new CartInput(List.of(new Selection(offer.id, day, 1, 1)), "Khách +84", "+84 901 234 567",
        UUID.randomUUID().toString(), List.of(), "khach84@test.vn"), null);
    assertEquals(withCountryCode.id, service.guestLookup(withCountryCode.reference, "0901234567", withCountryCode.guestAccessCode).id);
    var local = service.createCart(new CartInput(List.of(new Selection(offer.id, day, 1, 1)), "Khách 0", "0901234567",
        UUID.randomUUID().toString(), List.of(), "khach0@test.vn"), null);
    assertEquals(local.id, service.guestLookup(local.reference, "+84901234567", local.guestAccessCode).id);
    assertThrows(Problem.class, () -> service.guestLookup(local.reference, "0901234568", local.guestAccessCode));
  }

  @Test
  void guestCanBookLookupViewAndCancelWithoutAccount() throws Exception {
    var session = new org.springframework.mock.web.MockHttpSession();
    String requestKey = UUID.randomUUID().toString().replace("-", "").substring(0, 20);
    var payload = Map.ofEntries(
        Map.entry("offerId", offer.id),
        Map.entry("date", day.toString()),
        Map.entry("guests", 1),
        Map.entry("rooms", 1),
        Map.entry("contactName", "Khách vãng lai"),
        Map.entry("phone", "0901234567"),
        Map.entry("email", "guest@example.vn"),
        Map.entry("requestKey", requestKey),
        Map.entry("children", 0),
        Map.entry("infants", 0),
        Map.entry("travelers", List.of()));

    var created = mvc.perform(post("/api/v1/bookings")
            .session(session).with(csrf()).contentType("application/json")
            .content(json.writeValueAsString(payload)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.viewUrl").value(org.hamcrest.Matchers.startsWith("/guest/bookings/")))
        .andReturn();
    var body = json.readTree(created.getResponse().getContentAsString());
    long id = body.path("id").asLong();
    String reference = body.path("reference").asText();
    String accessCode = body.path("guestAccessCode").asText();
    assertEquals(8, accessCode.length());
    var saved = service.bookings().findById(id).orElseThrow();
    assertNull(saved.accountId);
    assertEquals("guest@example.vn", saved.contactEmail);

    var guestDetail=mvc.perform(get("/guest/bookings/" + id).session(session))
        .andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.containsString(reference)))
        .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Khách vãng lai"))))
        .andReturn();
    var displayed=(Booking)guestDetail.getModelAndView().getModel().get("booking");
    assertNotEquals("0901234567",displayed.phone);
    assertNotEquals("guest@example.vn",displayed.contactEmail);
    mvc.perform(get("/guest/bookings/" + id)
            .session(new org.springframework.mock.web.MockHttpSession()))
        .andExpect(status().isNotFound());

    var lookupSession = new org.springframework.mock.web.MockHttpSession();
    String wrongCode=(accessCode.charAt(0)=='A'?"B":"A")+accessCode.substring(1);
    mvc.perform(post("/booking-lookup").session(new org.springframework.mock.web.MockHttpSession()).with(csrf())
            .param("reference", reference).param("phone", "090 123 4567")
            .param("accessCode", wrongCode))
        .andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.containsString("Không tìm thấy đơn phù hợp")));
    mvc.perform(post("/booking-lookup").session(lookupSession).with(csrf())
            .param("reference", reference).param("phone", "090 123 4567")
            .param("accessCode", accessCode))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/guest/bookings/" + id));
    mvc.perform(get("/guest/bookings/" + id).session(lookupSession))
        .andExpect(status().isOk());

    mvc.perform(post("/guest/bookings/" + id + "/support").session(lookupSession).with(csrf())
            .param("subject", "Kiểm tra đơn").param("message", "Xin hỗ trợ giao dịch"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/guest/bookings/" + id + "/support"));
    mvc.perform(get("/guest/bookings/" + id + "/support").session(lookupSession))
        .andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.containsString("Xin hỗ trợ giao dịch")));

    mvc.perform(post("/api/v1/guest/bookings/" + id + "/cancellations")
            .session(lookupSession).with(csrf()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("CANCELLED"));

    var wrongAccount=new Account();wrongAccount.email="wrong-guest@example.vn";wrongAccount.fullName="Không phải chủ đơn";
    wrongAccount.password="unused";wrongAccount.role="CUSTOMER";service.accounts().save(wrongAccount);
    mvc.perform(get("/").session(lookupSession).with(user(wrongAccount.email))).andExpect(status().isOk());
    assertNull(service.bookings().findById(id).orElseThrow().accountId);

    var guestAccount=new Account();guestAccount.email="guest@example.vn";guestAccount.fullName="Khách có tài khoản";
    guestAccount.password="unused";guestAccount.role="CUSTOMER";service.accounts().save(guestAccount);
    mvc.perform(get("/").session(lookupSession).with(user(guestAccount.email))).andExpect(status().isOk());
    assertEquals(guestAccount.id,service.bookings().findById(id).orElseThrow().accountId);
    mvc.perform(get("/bookings/"+id).with(user(guestAccount.email))).andExpect(status().isOk());
  }

  @Test
  void guestCheckoutRequiresValidEmail() throws Exception {
    String requestKey = UUID.randomUUID().toString().replace("-", "").substring(0, 20);
    String payload = """
        {"offerId":%d,"date":"%s","guests":1,"rooms":1,
         "contactName":"Khách vãng lai","phone":"0901234567",
         "requestKey":"%s","children":0,"infants":0,"travelers":[]}
        """.formatted(offer.id, day, requestKey);
    mvc.perform(post("/api/v1/bookings").with(csrf()).contentType("application/json").content(payload))
        .andExpect(status().isBadRequest());
    assertEquals(0, catalog.stocks().findById(stock.id).orElseThrow().reserved);
  }

  static List<TravelerInput> adults(int count) {
    var list = new ArrayList<TravelerInput>();
    for (int i = 1; i <= count; i++) list.add(new TravelerInput("Người lớn " + i, "ADULT"));
    return list;
  }

  CreateBooking input(Long id, int guests, String key) {
    return new CreateBooking(
        id, day, guests, 1, "Khách hàng", "0901234567", key, null, 0, 0, adults(guests));
  }

  Booking create(int guests) {
    return service.create(input(offer.id, guests, UUID.randomUUID().toString()), customer.email);
  }

  @Test
  void bookingReservesAndCancellationReleasesExactlyOnce() {
    var b = create(2);
    assertEquals(2, catalog.stocks().findById(stock.id).orElseThrow().reserved);
    service.cancel(b.id, customer.email);
    service.cancel(b.id, customer.email);
    assertEquals(0, catalog.stocks().findById(stock.id).orElseThrow().reserved);
    assertEquals("CANCELLED", service.bookings().findById(b.id).orElseThrow().status);
  }

  @Test
  void idempotentCreateDoesNotReserveTwice() {
    String key = UUID.randomUUID().toString();
    var a = service.create(input(offer.id, 1, key), customer.email);
    var b = service.create(input(offer.id, 1, key), customer.email);
    assertEquals(a.id, b.id);
    assertEquals(1, catalog.stocks().findById(stock.id).orElseThrow().reserved);
  }

  @Test
  void duplicatePaymentAndRefund() {
    var b = create(1);
    var payment = new PaymentInput("SUCCESS", UUID.randomUUID().toString());
    service.pay(b.id, customer.email, payment, false);
    service.pay(b.id, customer.email, payment, false);
    assertEquals(1, service.payments().findByBookingIdOrderByIdAsc(b.id).size());
    assertEquals("CONFIRMED", service.bookings().findById(b.id).orElseThrow().status);
    service.cancel(b.id, customer.email);
    assertEquals("REFUND_REQUESTED", service.bookings().findById(b.id).orElseThrow().paymentStatus);
    service.refund(b.id, "admin@uehvivu.vn");
    assertEquals("REFUNDED", service.bookings().findById(b.id).orElseThrow().paymentStatus);
  }

  @Test
  void failedPaymentCanBeRetried() {
    var b = create(1);
    service.pay(
        b.id, customer.email, new PaymentInput("FAILURE", UUID.randomUUID().toString()), false);
    assertEquals("PENDING_PAYMENT", service.bookings().findById(b.id).orElseThrow().status);
    service.pay(
        b.id, customer.email, new PaymentInput("SUCCESS", UUID.randomUUID().toString()), false);
    assertEquals("CONFIRMED", service.bookings().findById(b.id).orElseThrow().status);
  }

  @Test
  void expiryAndLatePaymentNeverConfirm() {
    var b = create(1);
    b.expiresAt = service.now().minusMinutes(1);
    service.bookings().save(b);
    service.pay(
        b.id, customer.email, new PaymentInput("SUCCESS", UUID.randomUUID().toString()), false);
    service.expire(b.id);
    assertEquals("EXPIRED", service.bookings().findById(b.id).orElseThrow().status);
    assertEquals(0, catalog.stocks().findById(stock.id).orElseThrow().reserved);
    assertTrue(service.payments().findByBookingIdOrderByIdAsc(b.id).isEmpty());
  }

  @Test
  void rollbackWhenOneComboComponentIsSoldOut() {
    Resource r = new Resource();
    r.name = "Last part";
    r.kind = "BUS";
    r.destination = "dalat";
    r.capacityPerUnit = 1;
    r.nightlyPrice = BigDecimal.ZERO;
    catalog.resources().save(r);
    Stock s = new Stock();
    s.resourceId = r.id;
    s.serviceDate = day;
    s.capacity = 0;
    catalog.stocks().save(s);
    Component p = new Component();
    p.offerId = offer.id;
    p.resourceId = r.id;
    p.basis = "GUEST";
    p.durationDays = 1;
    catalog.components().save(p);
    assertThrows(Problem.class, () -> create(1));
    assertEquals(0, catalog.stocks().findById(stock.id).orElseThrow().reserved);
    assertTrue(service.bookings().findByAccountIdOrderByCreatedAtDesc(customer.id).isEmpty());
  }

  @Test
  void concurrentBookingsOnDifferentOffersShareStockSafely() throws Exception {
    stock.capacity = 1;
    catalog.stocks().save(stock);
    Offer other = new Offer();
    other.title = "Other";
    other.kind = "TOUR";
    other.destination = "dalat";
    other.description = "Test";
    other.subtitle = "Test";
    other.imageKey = "dalat";
    other.price = BigDecimal.valueOf(100000);
    catalog.offers().save(other);
    Component p = new Component();
    p.offerId = other.id;
    p.resourceId = resource.id;
    p.basis = "GUEST";
    p.durationDays = 1;
    catalog.components().save(p);
    Account second = new Account();
    second.email = UUID.randomUUID() + "@test.vn";
    second.fullName = "Second buyer";
    second.password = "unused";
    second.role = "CUSTOMER";
    service.accounts().save(second);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    CountDownLatch start = new CountDownLatch(1);
    try {
      var futures = new ArrayList<Future<Boolean>>();
      for (Long id : List.of(offer.id, other.id))
        futures.add(
            pool.submit(
                () -> {
                  start.await();
                  try {
                    service.create(
                        input(id, 1, UUID.randomUUID().toString()),
                        id.equals(offer.id) ? customer.email : second.email);
                    return true;
                  } catch (Problem e) {
                    assertEquals(409, e.status);
                    return false;
                  }
                }));
      start.countDown();
      int success = 0;
      for (var future : futures) if (future.get(15, TimeUnit.SECONDS)) success++;
      assertEquals(1, success);
      assertEquals(1, catalog.stocks().findById(stock.id).orElseThrow().reserved);
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  void roomCapacityAndRoomPricingAreEnforced() {
    var combo = catalog.search("COMBO", "dalat", null).getFirst();
    assertThrows(Problem.class, () -> catalog.quote(new Selection(combo.id, day, 3, 1)));
    var a = catalog.quote(new Selection(combo.id, day, 2, 1));
    var b = catalog.quote(new Selection(combo.id, day, 2, 2));
    assertTrue(b.total().compareTo(a.total()) > 0);
  }

  @Test
  void ownerAuthorizationCsrfAndAdminProtection() throws Exception {
    var b = create(1);
    mvc.perform(get("/api/v1/bookings/" + b.id)).andExpect(status().isUnauthorized());
    mvc.perform(get("/api/v1/admin/offers").with(user(customer.email).roles("CUSTOMER")))
        .andExpect(status().isForbidden());
    mvc.perform(post("/api/v1/bookings/" + b.id + "/cancellations").with(user(customer.email)))
        .andExpect(status().isForbidden());
    mvc.perform(get("/api/v1/bookings/" + b.id).with(user(customer.email)))
        .andExpect(status().isOk());
    Account other = new Account();
    other.email = UUID.randomUUID() + "@test.vn";
    other.fullName = "Other";
    other.role = "CUSTOMER";
    other.password = "unused";
    service.accounts().save(other);
    mvc.perform(get("/api/v1/bookings/" + b.id).with(user(other.email)))
        .andExpect(status().isNotFound());
  }

  @Test
  void publicPagesAndAuthenticatedPagesRender() throws Exception {
    for (String path :
        List.of(
            "/",
            "/explore",
            "/offers/" + offer.id,
            "/login",
            "/register",
            "/about",
            "/faq",
            "/policies",
            "/contact",
            "/blog")) mvc.perform(get(path)).andExpect(status().isOk());
    mvc.perform(get("/admin").with(user("admin@uehvivu.vn").roles("ADMIN")))
        .andExpect(status().isOk());
    var b = create(1);
    mvc.perform(get("/bookings").with(user(customer.email))).andExpect(status().isOk());
    mvc.perform(get("/bookings/" + b.id).with(user(customer.email))).andExpect(status().isOk());
    mvc.perform(get("/offers/" + offer.id).with(user(customer.email))).andExpect(status().isOk());
  }

  @Test
  void cannotReduceCapacityBelowReserved() {
    create(2);
    assertThrows(Problem.class, () -> catalog.stock(new StockInput(resource.id, day, 1)));
    assertEquals(3, catalog.stocks().findById(stock.id).orElseThrow().capacity);
  }

  @Test
  void quoteRejectsInvalidInput() throws Exception {
    mvc.perform(
            post("/api/v1/quotes")
                .with(csrf())
                .contentType("application/json")
                .content(
                    "{\"offerId\":"
                        + offer.id
                        + ",\"date\":\""
                        + day
                        + "\",\"guests\":0,\"rooms\":1}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void aDayWithoutScheduleIsAnUnavailableQuoteButStillCannotBeBooked() throws Exception {
    var noSchedule = day.plusDays(3);
    mvc.perform(post("/api/v1/quotes").with(csrf()).contentType("application/json")
            .content("{\"offerId\":" + offer.id + ",\"date\":\"" + noSchedule + "\",\"guests\":1,\"rooms\":1}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.available").value(false))
        .andExpect(jsonPath("$.details[0]").value(org.hamcrest.Matchers.startsWith("Chưa có lịch bán")));
    var problem = assertThrows(Problem.class,
        () -> service.create(new CreateBooking(offer.id, noSchedule, 1, 1, "Khách", "0901234567", UUID.randomUUID().toString(), null, 0, 0, List.of()), customer.email));
    assertEquals(409, problem.status);
  }

  @Test
  void pagesSendBrowserSecurityHeaders() throws Exception {
    mvc.perform(get("/"))
        .andExpect(header().string("Content-Security-Policy", org.hamcrest.Matchers.containsString("frame-ancestors 'none'")))
        .andExpect(header().string("Content-Security-Policy", org.hamcrest.Matchers.containsString("script-src 'self' https://challenges.cloudflare.com;")))
        .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
        .andExpect(header().string("Permissions-Policy", org.hamcrest.Matchers.containsString("camera=()")))
        .andExpect(header().string("X-Frame-Options", "DENY"))
        .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    // Without email there is no reset link to send, so the page points to support instead.
    mvc.perform(get("/forgot-password")).andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.containsString("Hiện chưa gửi được email")));
  }

  @Test
  void cartCombinesItemsAndReleasesAggregatedInventory() {
    var input =
        new CartInput(
            List.of(new Selection(offer.id, day, 1, 1), new Selection(offer.id, day, 2, 1)),
            "Khách giỏ",
            "0901234567",
            UUID.randomUUID().toString(),
            adults(2));
    var b = service.createCart(input, customer.email);
    assertEquals(2, service.items(b.id).size());
    assertEquals(0, BigDecimal.valueOf(300000).compareTo(b.total));
    assertEquals(3, catalog.stocks().findById(stock.id).orElseThrow().reserved);
    assertEquals(b.id, service.createCart(input, customer.email).id);
    service.cancel(b.id, customer.email);
    assertEquals(0, catalog.stocks().findById(stock.id).orElseThrow().reserved);
  }

  @Test
  void cartQuoteChecksSharedInventoryAndRollback() {
    var selections =
        List.of(new Selection(offer.id, day, 2, 1), new Selection(offer.id, day, 2, 1));
    assertFalse(catalog.cartQuote(new CartQuoteInput(selections)).available());
    assertThrows(
        Problem.class,
        () ->
            service.createCart(
                new CartInput(
                    selections, "Khách", "0901234567", UUID.randomUUID().toString(), adults(2)),
                customer.email));
    assertEquals(0, catalog.stocks().findById(stock.id).orElseThrow().reserved);
    assertTrue(service.bookings().findByAccountIdOrderByCreatedAtDesc(customer.id).isEmpty());
  }

  @Test
  void stockRangeIsAtomicWhenOneDayCannotBeReduced() {
    Stock next = new Stock();
    next.resourceId = resource.id;
    next.serviceDate = day.plusDays(1);
    next.capacity = 5;
    next.reserved = 4;
    catalog.stocks().save(next);
    assertThrows(
        Problem.class,
        () -> catalog.stockRange(new StockRangeInput(resource.id, day, day.plusDays(1), 2)));
    assertEquals(3, catalog.stocks().findById(stock.id).orElseThrow().capacity);
    assertEquals(5, catalog.stocks().findById(next.id).orElseThrow().capacity);
  }

  @Test
  void resourceTypeCannotChangeAndNewRangeCanBeOpened() {
    var created =
        catalog.saveResource(
            null, new ResourceInput("Phòng mới", "ROOM", "dalat", 3, BigDecimal.valueOf(800000)));
    assertThrows(
        Problem.class,
        () ->
            catalog.saveResource(
                created.id, new ResourceInput("Đổi sai", "BUS", "dalat", 1, BigDecimal.ZERO)));
    assertEquals(3, catalog.stockRange(new StockRangeInput(created.id, day, day.plusDays(2), 7)));
    assertEquals(
        7,
        catalog
            .stocks()
            .findByResourceIdAndServiceDate(created.id, day.plusDays(2))
            .orElseThrow()
            .capacity);
  }

  @Test
  void cartEndpointsValidateGuestCheckoutAndRequireOwnershipForOrders() throws Exception {
    mvc.perform(get("/cart")).andExpect(status().isOk());
    mvc.perform(get("/cart").with(user(customer.email))).andExpect(status().isOk());
    mvc.perform(
            post("/api/v1/bookings/cart")
                .with(csrf())
                .contentType("application/json")
                .content("{}"))
        .andExpect(status().isBadRequest());
    var b = create(1);
    mvc.perform(get("/api/v1/bookings/" + b.id + "/items").with(user(customer.email)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].title").value(offer.title));
    mvc.perform(
            post("/api/v1/admin/resources")
                .with(user(customer.email))
                .with(csrf())
                .contentType("application/json")
                .content("{}"))
        .andExpect(status().isForbidden());
  }

  @Test
  void cartApiValidatesEveryNestedSelection() throws Exception {
    String invalid =
        "{\"items\":[{\"offerId\":"
            + offer.id
            + ",\"date\":\""
            + day
            + "\",\"guests\":0,\"rooms\":1}]}";
    mvc.perform(
            post("/api/v1/cart-quotes")
                .with(csrf())
                .contentType("application/json")
                .content(invalid))
        .andExpect(status().isBadRequest());
  }

  Resource roomResource() {
    Resource room = new Resource();
    room.name = "Test room";
    room.kind = "ROOM";
    room.destination = "dalat";
    room.capacityPerUnit = 2;
    room.nightlyPrice = BigDecimal.valueOf(400000);
    return catalog.resources().save(room);
  }

  @Test
  void roomStayChecksEveryNightAndPricesEachNight() {
    Resource room = roomResource();
    Offer stay = new Offer();
    stay.title = "Test room offer";
    stay.kind = "ROOM";
    stay.destination = "dalat";
    stay.description = "Test";
    stay.subtitle = "Test";
    stay.imageKey = "dalat";
    stay.price = BigDecimal.valueOf(500000);
    stay.nights = 1;
    catalog.offers().save(stay);
    Component p = new Component();
    p.offerId = stay.id;
    p.resourceId = room.id;
    p.basis = "ROOM";
    p.durationDays = 1;
    catalog.components().save(p);
    var nights = new ArrayList<Stock>();
    for (int i = 0; i < 3; i++) {
      Stock s = new Stock();
      s.resourceId = room.id;
      s.serviceDate = day.plusDays(i);
      s.capacity = 2;
      nights.add(catalog.stocks().save(s));
    }
    RoomRate weekend = new RoomRate();
    weekend.resourceId = room.id;
    weekend.rateDate = day.plusDays(1);
    weekend.price = BigDecimal.valueOf(800000);
    catalog.rates().save(weekend);

    var quote = catalog.quote(new Selection(stay.id, day, 2, 1, day.plusDays(3)));
    assertEquals(3, quote.nights());
    assertEquals(0, BigDecimal.valueOf(1800000).compareTo(quote.total()));
    assertEquals(1, catalog.quote(new Selection(stay.id, day, 2, 1)).nights());
    // The fourth night has no schedule, so a 4-night stay is refused.
    assertEquals(
        409,
        assertThrows(
                Problem.class,
                () -> catalog.quote(new Selection(stay.id, day, 2, 1, day.plusDays(4))))
            .status);
    for (var end : List.of(day, day.plusDays(15)))
      assertEquals(
          400,
          assertThrows(Problem.class, () -> catalog.quote(new Selection(stay.id, day, 2, 1, end)))
              .status);
    assertEquals(
        400,
        assertThrows(
                Problem.class,
                () -> catalog.quote(new Selection(offer.id, day, 1, 1, day.plusDays(1))))
            .status);

    var booked =
        service.create(
            new CreateBooking(
                stay.id,
                day,
                2,
                1,
                "Khách phòng",
                "0901234567",
                UUID.randomUUID().toString(),
                day.plusDays(3),
                0,
                0,
                adults(2)),
            customer.email);
    assertEquals(0, BigDecimal.valueOf(1800000).compareTo(booked.total));
    assertEquals(3, booked.nights);
    var item = service.items(booked.id).getFirst();
    assertEquals(3, item.nights);
    assertEquals(day.plusDays(3), item.endDate);
    for (var s : nights) assertEquals(1, catalog.stocks().findById(s.id).orElseThrow().reserved);

    // One full night refuses the whole stay and reserves none of the other nights.
    var middle = catalog.stocks().findById(nights.get(1).id).orElseThrow();
    middle.capacity = 1;
    catalog.stocks().save(middle);
    assertFalse(catalog.quote(new Selection(stay.id, day, 2, 1, day.plusDays(3))).available());
    assertThrows(
        Problem.class,
        () ->
            service.create(
                new CreateBooking(
                    stay.id,
                    day,
                    2,
                    1,
                    "Khách phòng",
                    "0901234567",
                    UUID.randomUUID().toString(),
                    day.plusDays(3),
                    0,
                    0,
                    adults(2)),
                customer.email));
    for (var s : nights) assertEquals(1, catalog.stocks().findById(s.id).orElseThrow().reserved);
  }

  @Test
  void comboRoomNightsUseNightlyRates() {
    var combo = catalog.search("COMBO", "dalat", null).getFirst();
    var roomPart =
        catalog.components().findByOfferIdOrderByIdAsc(combo.id).stream()
            .filter(c -> c.basis.equals("ROOM"))
            .findFirst()
            .orElseThrow();
    LocalDate start = day.plusDays(30);
    var weekday = List.of(start.getDayOfWeek().getValue());
    catalog.setRoomRates(
        new RoomRateInput(roomPart.resourceId, start, start, BigDecimal.valueOf(700000), weekday));
    var before = catalog.quote(new Selection(combo.id, start, 2, 2));
    catalog.setRoomRates(
        new RoomRateInput(roomPart.resourceId, start, start, BigDecimal.valueOf(800000), weekday));
    var after = catalog.quote(new Selection(combo.id, start, 2, 2));
    // 100.000 ₫ more for that night × 2 rooms; the package keeps its own number of nights.
    assertEquals(
        0, BigDecimal.valueOf(200000).compareTo(after.subtotal().subtract(before.subtotal())));
    assertEquals(combo.nights, after.nights());
  }

  @Test
  void adminSetsAndClearsNightlyRatesForChosenWeekdays() throws Exception {
    Resource room = roomResource();
    var admin = user("admin@uehvivu.vn").roles("ADMIN");
    LocalDate to = day.plusDays(13);
    long weekendNights =
        day.datesUntil(to.plusDays(1))
            .filter(
                d -> d.getDayOfWeek() == DayOfWeek.FRIDAY || d.getDayOfWeek() == DayOfWeek.SATURDAY)
            .count();
    String body =
        "{\"resourceId\":%d,\"from\":\"%s\",\"to\":\"%s\",\"price\":%s,\"weekdays\":[5,6]}";
    mvc.perform(
            put("/api/v1/admin/room-rates")
                .with(admin)
                .with(csrf())
                .contentType("application/json")
                .content(body.formatted(room.id, day, to, "650000")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.updated").value((int) weekendNights));
    var saved = catalog.roomRates(room.id, day, to);
    assertEquals(weekendNights, saved.size());
    assertTrue(
        saved.stream()
            .allMatch(
                r ->
                    r.rateDate.getDayOfWeek().getValue() >= 5
                        && r.rateDate.getDayOfWeek().getValue() <= 6
                        && r.price.compareTo(BigDecimal.valueOf(650000)) == 0));
    mvc.perform(
            get("/api/v1/admin/room-rates")
                .with(admin)
                .param("resourceId", room.id.toString())
                .param("from", day.toString())
                .param("to", to.toString()))
        .andExpect(jsonPath("$.totalItems").value((int) weekendNights));
    mvc.perform(
            put("/api/v1/admin/room-rates")
                .with(admin)
                .with(csrf())
                .contentType("application/json")
                .content(body.formatted(room.id, day, to, "null")))
        .andExpect(status().isOk());
    assertTrue(catalog.roomRates(room.id, day, to).isEmpty());
    // Only room resources take nightly rates; ranges are capped; customers cannot call it.
    mvc.perform(
            put("/api/v1/admin/room-rates")
                .with(admin)
                .with(csrf())
                .contentType("application/json")
                .content(body.formatted(resource.id, day, to, "650000")))
        .andExpect(status().isBadRequest());
    mvc.perform(
            put("/api/v1/admin/room-rates")
                .with(admin)
                .with(csrf())
                .contentType("application/json")
                .content(body.formatted(room.id, day, day.plusDays(120), "650000")))
        .andExpect(status().isBadRequest());
    mvc.perform(
            put("/api/v1/admin/room-rates")
                .with(user(customer.email).roles("CUSTOMER"))
                .with(csrf())
                .contentType("application/json")
                .content(body.formatted(room.id, day, to, "650000")))
        .andExpect(status().isForbidden());
  }

  @Test
  void adminSearchFiltersAndPagesInTheDatabase() throws Exception {
    String tag = "Tìm " + UUID.randomUUID().toString().substring(0, 8);
    var created = new ArrayList<Booking>();
    for (int i = 0; i < 3; i++)
      created.add(
          service.create(
              new CreateBooking(
                  offer.id,
                  day,
                  1,
                  1,
                  tag + " " + i,
                  "0901234567",
                  UUID.randomUUID().toString(),
                  null,
                  0,
                  0,
                  adults(1)),
              customer.email));
    service.cancel(created.get(0).id, customer.email);
    var admin = user("admin@uehvivu.vn").roles("ADMIN");
    String url = "/api/v1/admin/bookings";

    // No filter at all: the default admin view.
    for (String sort : List.of("created", "start"))
      mvc.perform(get(url).param("sort", sort).with(admin))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.totalItems").value(org.hamcrest.Matchers.greaterThanOrEqualTo(3)));
    mvc.perform(get(url).param("q", tag).param("size", "2").with(admin))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalItems").value(3))
        .andExpect(jsonPath("$.totalPages").value(2))
        .andExpect(jsonPath("$.items.length()").value(2))
        .andExpect(jsonPath("$.items[0].email").value(customer.email));
    mvc.perform(get(url).param("q", tag).param("size", "2").param("page", "1").with(admin))
        .andExpect(jsonPath("$.items.length()").value(1));
    mvc.perform(get(url).param("q", tag).param("status", "CANCELLED").with(admin))
        .andExpect(jsonPath("$.totalItems").value(1))
        .andExpect(jsonPath("$.items[0].id").value(created.get(0).id.intValue()));
    String reference = created.get(1).reference;
    mvc.perform(get(url).param("q", reference.substring(3, 13).toLowerCase()).with(admin))
        .andExpect(jsonPath("$.totalItems").value(1))
        .andExpect(jsonPath("$.items[0].id").value(created.get(1).id.intValue()));
    mvc.perform(get(url).param("q", customer.email.substring(0, 8).toUpperCase()).with(admin))
        .andExpect(jsonPath("$.totalItems").value(3));
    mvc.perform(get(url).param("q", tag).param("from", day.plusDays(1).toString()).with(admin))
        .andExpect(jsonPath("$.totalItems").value(0));
    // With LIKE these would match "Tìm xxxxxxxx 0"; locate() must treat them literally.
    for (String wildcard : List.of("%", "_", "[ ]"))
      mvc.perform(get(url).param("q", tag + wildcard).with(admin))
          .andExpect(jsonPath("$.totalItems").value(0));

    // Seeded sample bookings stay out of the operational list unless asked for.
    var sample = service.bookings().findById(created.get(2).id).orElseThrow();
    sample.requestKey = "sample-" + UUID.randomUUID();
    service.bookings().save(sample);
    mvc.perform(get(url).param("q", tag).with(admin)).andExpect(jsonPath("$.totalItems").value(2));
    mvc.perform(get(url).param("q", tag).param("samples", "true").with(admin))
        .andExpect(jsonPath("$.totalItems").value(3));

    mvc.perform(get(url).param("status", "HACKED").with(admin)).andExpect(status().isBadRequest());
    mvc.perform(
            get(url)
                .param("from", day.plusDays(2).toString())
                .param("to", day.toString())
                .with(admin))
        .andExpect(status().isBadRequest());
    mvc.perform(get(url).with(user(customer.email).roles("CUSTOMER")))
        .andExpect(status().isForbidden());
  }

  static int count(String html, String marker) {
    return html.split(java.util.regex.Pattern.quote(marker), -1).length - 1;
  }

  String page(String url, String... params) throws Exception {
    var request = get(url).with(user(customer.email));
    for (int i = 0; i < params.length; i += 2) request.param(params[i], params[i + 1]);
    return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse()
        .getContentAsString();
  }

  @Test
  void listPagesArePagedInTheDatabaseAndKeepTheirFilters() throws Exception {
    String word = "phantrang" + UUID.randomUUID().toString().substring(0, 6);
    for (int i = 0; i < 15; i++) {
      Offer o = new Offer();
      o.title = "Tour " + word + " " + i;
      o.kind = "TOUR";
      o.destination = "dalat";
      o.description = "Test";
      o.subtitle = "Test";
      o.imageKey = "dalat";
      o.price = BigDecimal.valueOf(100000);
      catalog.offers().save(o);
    }
    String first = page("/explore", "q", word);
    assertEquals(12, count(first, "class=\"trip-card\""));
    assertTrue(first.contains("15 lựa chọn"));
    assertTrue(first.contains("href=\"/explore?q=" + word + "&amp;page=2\""));
    String second = page("/explore", "q", word, "page", "2");
    assertEquals(3, count(second, "class=\"trip-card\""));
    assertTrue(second.contains("Hiển thị 13–15 trong 15 lựa chọn"));
    // Past the end shows the last page; an invalid number shows the first.
    assertEquals(3, count(page("/explore", "q", word, "page", "99"), "class=\"trip-card\""));
    assertEquals(12, count(page("/explore", "q", word, "page", "abc"), "class=\"trip-card\""));

    stock.capacity = 20;
    catalog.stocks().save(stock);
    for (int i = 0; i < 11; i++) create(1);
    assertEquals(10, count(page("/bookings"), "class=\"booking-row\""));
    assertEquals(1, count(page("/bookings", "page", "2"), "class=\"booking-row\""));

    for (int i = 0; i < 9; i++)
      content.savePost(
          null,
          new PostInput(
              "Bài phân trang " + word + " " + i, "", "Tóm tắt", "Nội dung.", "dalat", true));
    assertEquals(9, count(page("/blog"), "class=\"trip-card\""));
    assertTrue(count(page("/blog", "page", "2"), "class=\"trip-card\"") >= 1);

    var admin = user("admin@uehvivu.vn").roles("ADMIN");
    long offers = catalog.offers().count();
    // Admin tables show 15 rows per page unless a size is asked for.
    for (String table : List.of("offers", "resources", "posts", "faqs", "bookings"))
      mvc.perform(get("/api/v1/admin/" + table).with(admin))
          .andExpect(jsonPath("$.size").value(15))
          .andExpect(jsonPath("$.items.length()").value(org.hamcrest.Matchers.lessThanOrEqualTo(15)));
    mvc.perform(get("/api/v1/admin/offers").with(admin))
        .andExpect(jsonPath("$.items.length()").value(15));
    mvc.perform(get("/api/v1/admin/offers").param("size", "5").with(admin))
        .andExpect(jsonPath("$.items.length()").value(5))
        .andExpect(jsonPath("$.totalItems").value((int) offers));
    mvc.perform(get("/api/v1/admin/offers").param("size", "5").param("page", "9999").with(admin))
        .andExpect(jsonPath("$.page").value((int) ((offers - 1) / 5)));
    mvc.perform(get("/api/v1/admin/resources").param("size", "3").with(admin))
        .andExpect(jsonPath("$.items.length()").value(3));
    mvc.perform(get("/api/v1/admin/resources/all").with(admin))
        .andExpect(jsonPath("$.length()").value((int) catalog.resources().count()));
    mvc.perform(get("/api/v1/admin/faqs").param("size", "2").with(admin))
        .andExpect(jsonPath("$.items.length()").value(2));
    mvc.perform(get("/api/v1/admin/posts").param("size", "4").with(admin))
        .andExpect(jsonPath("$.items.length()").value(4));
    mvc.perform(get("/api/v1/admin/offers").param("size", "51").with(admin))
        .andExpect(status().isBadRequest());
  }

  @Test
  void childrenAndInfantsArePricedSeatedAndListedAsTravelers() throws Exception {
    // Test offer: tour at 100.000 ₫ per adult, children 75%, infants free, 3 seats on `day`.
    var quote = catalog.quote(new Selection(offer.id, day, 3, 1, null, 1, 1));
    assertEquals(0, BigDecimal.valueOf(275000).compareTo(quote.total()));
    assertTrue(quote.details().stream().anyMatch(d -> d.startsWith("Trẻ em 2–11 tuổi: 1 ×")));
    // At least one adult; no more infants than adults.
    for (var bad :
        List.of(
            new Selection(offer.id, day, 1, 1, null, 1, 0),
            new Selection(offer.id, day, 2, 1, null, 1, 2)))
      assertEquals(400, assertThrows(Problem.class, () -> catalog.quote(bad)).status);

    var group =
        List.of(
            new TravelerInput("Nguyễn An", "ADULT"),
            new TravelerInput("Trần Bình", "ADULT"),
            new TravelerInput("Bé Cốm", "CHILD"),
            new TravelerInput("Bé Na", "INFANT"));
    // Partial lists are allowed; too many people in an age group are rejected.
    for (var wrong : List.of(adults(4)))
      assertEquals(
          400,
          assertThrows(
                  Problem.class,
                  () ->
                      service.create(
                          new CreateBooking(
                              offer.id, day, 3, 1, "Khách", "0901234567",
                              UUID.randomUUID().toString(), null, 1, 1, wrong),
                          customer.email))
              .status);
    assertEquals(0, catalog.stocks().findById(stock.id).orElseThrow().reserved);

    var b =
        service.create(
            new CreateBooking(
                offer.id, day, 3, 1, "Khách", "0901234567", UUID.randomUUID().toString(), null,
                1, 1, group),
            customer.email);
    assertEquals(0, BigDecimal.valueOf(275000).compareTo(b.total));
    // The infant takes no seat: 2 adults + 1 child fill the 3 seats.
    assertEquals(3, catalog.stocks().findById(stock.id).orElseThrow().reserved);
    var item = service.items(b.id).getFirst();
    assertEquals(1, item.children);
    assertEquals(1, item.infants);
    assertEquals(
        List.of("Nguyễn An", "Trần Bình", "Bé Cốm", "Bé Na"),
        service.travelers(b.id).stream().map(t -> t.fullName).toList());
    mvc.perform(get("/bookings/" + b.id).with(user(customer.email)))
        .andExpect(content().string(org.hamcrest.Matchers.containsString("Bé Cốm")))
        .andExpect(content().string(org.hamcrest.Matchers.containsString("2 người lớn · 1 trẻ em · 1 em bé")));

    // Admins set the child and infant shares per offer.
    String json =
        "{\"title\":\"Test offer\",\"kind\":\"TOUR\",\"destination\":\"dalat\",\"description\":"
            + "\"Test service\",\"subtitle\":\"Test\",\"price\":100000,\"nights\":0,"
            + "\"discountPercent\":0,\"active\":true,\"childPercent\":50,\"infantPercent\":10}";
    mvc.perform(
            put("/api/v1/admin/offers/" + offer.id)
                .with(user("admin@uehvivu.vn").roles("ADMIN"))
                .with(csrf())
                .contentType("application/json")
                .content(json))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.childPercent").value(50));
    assertEquals(
        0,
        BigDecimal.valueOf(260000)
            .compareTo(catalog.quote(new Selection(offer.id, day, 3, 1, null, 1, 1)).total()));
    // Omitting the shares is refused rather than silently charging children nothing.
    mvc.perform(
            put("/api/v1/admin/offers/" + offer.id)
                .with(user("admin@uehvivu.vn").roles("ADMIN"))
                .with(csrf())
                .contentType("application/json")
                .content(json.replace(",\"childPercent\":50,\"infantPercent\":10", "")))
        .andExpect(status().isBadRequest());
  }

  @Test
  void guidePostsAndFaqComeFromTheDatabaseAndAdminsEditThem() throws Exception {
    var has = (java.util.function.Function<String, org.hamcrest.Matcher<String>>)
        org.hamcrest.Matchers::containsString;
    // Content that used to be hard-coded is served from the V5 migration.
    mvc.perform(get("/faq")).andExpect(content().string(has.apply("Giá phòng có khác nhau")));
    mvc.perform(get("/blog")).andExpect(content().string(has.apply("Hành lý nhẹ. Trải nghiệm đầy.")));
    mvc.perform(get("/blog/hanh-ly-nhe-trai-nghiem-day"))
        .andExpect(status().isOk())
        .andExpect(content().string(has.apply("<h2>Chọn phòng đúng cho cả nhóm</h2>")))
        .andExpect(content().string(has.apply("<li>Sạc, pin dự phòng")));

    var admin = user("admin@uehvivu.vn").roles("ADMIN");
    String slug = "bai-thu-" + UUID.randomUUID().toString().substring(0, 8);
    String post =
        "{\"title\":\"%s\",\"slug\":\"%s\",\"summary\":\"Tóm tắt\",\"body\":\"## Mục"
            + " <script>alert(1)</script>\\nĐoạn văn.\\n\\n- Ý một\",\"imageKey\":\"dalat\","
            + "\"published\":%s}";
    String created =
        mvc.perform(
                post("/api/v1/admin/posts")
                    .with(admin)
                    .with(csrf())
                    .contentType("application/json")
                    .content(post.formatted("Bài thử", slug, "false")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.publishedAt").doesNotExist())
            .andReturn()
            .getResponse()
            .getContentAsString();
    int postId = com.jayway.jsonpath.JsonPath.read(created, "$.id");
    // Drafts stay private.
    mvc.perform(get("/blog/" + slug)).andExpect(status().isNotFound());
    mvc.perform(
            put("/api/v1/admin/posts/" + postId)
                .with(admin)
                .with(csrf())
                .contentType("application/json")
                .content(post.formatted("Bài thử", slug, "true")))
        .andExpect(jsonPath("$.publishedAt").isNotEmpty());
    mvc.perform(get("/blog/" + slug))
        .andExpect(status().isOk())
        .andExpect(content().string(has.apply("&lt;script&gt;alert(1)&lt;/script&gt;")))
        .andExpect(content().string(org.hamcrest.Matchers.not(has.apply("<script>alert"))))
        .andExpect(content().string(has.apply("<li>Ý một</li>")));
    // The address is generated from a Vietnamese title; duplicates and bad addresses are refused.
    mvc.perform(
            post("/api/v1/admin/posts")
                .with(admin)
                .with(csrf())
                .contentType("application/json")
                .content(post.formatted("Đi Đà Lạt mùa đông", "", "false")))
        .andExpect(jsonPath("$.slug").value("di-da-lat-mua-dong"));
    mvc.perform(
            post("/api/v1/admin/posts")
                .with(admin)
                .with(csrf())
                .contentType("application/json")
                .content(post.formatted("Khác", slug, "false")))
        .andExpect(status().isConflict());
    mvc.perform(
            post("/api/v1/admin/posts")
                .with(admin)
                .with(csrf())
                .contentType("application/json")
                .content(post.formatted("Khác", "Sai Đường Dẫn", "false")))
        .andExpect(status().isBadRequest());

    String faq = "{\"question\":\"Câu hỏi thử?\",\"answer\":\"Trả lời thử.\",\"sortOrder\":5,"
        + "\"published\":%s}";
    String createdFaq =
        mvc.perform(
                post("/api/v1/admin/faqs")
                    .with(admin)
                    .with(csrf())
                    .contentType("application/json")
                    .content(faq.formatted("true")))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    int faqId = com.jayway.jsonpath.JsonPath.read(createdFaq, "$.id");
    String faqPage = mvc.perform(get("/faq")).andReturn().getResponse().getContentAsString();
    assertTrue(faqPage.indexOf("Câu hỏi thử?") < faqPage.indexOf("Combo gồm những dịch vụ gì?"));
    mvc.perform(
            put("/api/v1/admin/faqs/" + faqId)
                .with(admin)
                .with(csrf())
                .contentType("application/json")
                .content(faq.formatted("false")))
        .andExpect(status().isOk());
    mvc.perform(get("/faq"))
        .andExpect(content().string(org.hamcrest.Matchers.not(has.apply("Câu hỏi thử?"))));
    mvc.perform(delete("/api/v1/admin/faqs/" + faqId).with(admin).with(csrf()))
        .andExpect(status().isNoContent());
    mvc.perform(delete("/api/v1/admin/posts/" + postId).with(admin).with(csrf()))
        .andExpect(status().isNoContent());
    mvc.perform(get("/blog/" + slug)).andExpect(status().isNotFound());
    mvc.perform(
            post("/api/v1/admin/faqs")
                .with(user(customer.email).roles("CUSTOMER"))
                .with(csrf())
                .contentType("application/json")
                .content(faq.formatted("true")))
        .andExpect(status().isForbidden());
  }

  @Test
  void customerEditsProfileAndChangesPassword() throws Exception {
    customer.password = encoder.encode("MatKhauCu-2026");
    service.accounts().save(customer);
    var me = user(customer.email).roles("CUSTOMER");
    mvc.perform(get("/account").accept(org.springframework.http.MediaType.TEXT_HTML))
        .andExpect(redirectedUrlPattern("**/login"));
    mvc.perform(get("/account").with(me)).andExpect(status().isOk());

    mvc.perform(
            post("/account/profile")
                .with(me)
                .with(csrf())
                .param("fullName", "  Tên Mới  ")
                .param("phone", "0909 123 456"))
        .andExpect(redirectedUrl("/account"))
        .andExpect(flash().attributeExists("profileMessage"));
    var saved = service.accounts().findByEmail(customer.email).orElseThrow();
    assertEquals("Tên Mới", saved.fullName);
    assertEquals("0909 123 456", saved.phone);
    // The booking form is pre-filled with the saved phone.
    mvc.perform(get("/offers/" + offer.id).with(me))
        .andExpect(
            content().string(org.hamcrest.Matchers.containsString("value=\"0909 123 456\"")));
    mvc.perform(
            post("/account/profile")
                .with(me)
                .with(csrf())
                .param("fullName", "Tên")
                .param("phone", "abc"))
        .andExpect(flash().attributeExists("profileError"));
    assertEquals(
        "0909 123 456", service.accounts().findByEmail(customer.email).orElseThrow().phone);

    String[][] refused = {
      {"sai-mat-khau", "MatKhauMoi-2026", "MatKhauMoi-2026"},
      {"MatKhauCu-2026", "MatKhauMoi-2026", "MatKhauKhac-2026"},
      {"MatKhauCu-2026", "ngan", "ngan"},
      {"MatKhauCu-2026", "MatKhauCu-2026", "MatKhauCu-2026"}
    };
    for (String[] c : refused)
      mvc.perform(
              post("/account/password")
                  .with(me)
                  .with(csrf())
                  .param("currentPassword", c[0])
                  .param("newPassword", c[1])
                  .param("confirmPassword", c[2]))
          .andExpect(flash().attributeExists("passwordError"));
    mvc.perform(
            post("/account/password")
                .with(me)
                .with(csrf())
                .param("currentPassword", "MatKhauCu-2026")
                .param("newPassword", "MatKhauMoi-2026")
                .param("confirmPassword", "MatKhauMoi-2026"))
        .andExpect(flash().attributeExists("passwordMessage"));
    mvc.perform(
            post("/login")
                .with(csrf())
                .param("username", customer.email)
                .param("password", "MatKhauMoi-2026"))
        .andExpect(redirectedUrl("/"));
    mvc.perform(
            post("/login")
                .with(csrf())
                .param("username", customer.email)
                .param("password", "MatKhauCu-2026"))
        .andExpect(redirectedUrl("/login?error"));
  }

  @Test
  void repeatedFailedLoginsAreThrottledPerAddress() throws Exception {
    customer.password = encoder.encode("MatKhauDung-2026");
    service.accounts().save(customer);
    String address = "10.9." + new Random().nextInt(250) + "." + new Random().nextInt(250);
    org.springframework.test.web.servlet.request.RequestPostProcessor from =
        r -> {
          r.setRemoteAddr(address);
          return r;
        };
    for (int i = 0; i < 5; i++)
      mvc.perform(
              post("/login")
                  .with(csrf())
                  .with(from)
                  .param("username", customer.email)
                  .param("password", "sai-" + i))
          .andExpect(redirectedUrl("/login?error"));
    // Even the right password is refused while this address is throttled for this account.
    mvc.perform(
            post("/login")
                .with(csrf())
                .with(from)
                .param("username", customer.email)
                .param("password", "MatKhauDung-2026")
                .param("next", "/cart"))
        .andExpect(redirectedUrl("/login?locked&next=/cart"));
    mvc.perform(get("/login").param("locked", ""))
        .andExpect(content().string(org.hamcrest.Matchers.containsString("quá nhiều lần")));
    // The owner signing in from another address is not locked out.
    mvc.perform(
            post("/login")
                .with(csrf())
                .with(
                    r -> {
                      r.setRemoteAddr("10.8.0.1");
                      return r;
                    })
                .param("username", customer.email)
                .param("password", "MatKhauDung-2026"))
        .andExpect(redirectedUrl("/"));
  }

  @Test
  void loginAndRegisterReturnOnlyToLocalPaths() throws Exception {
    customer.password = encoder.encode("MatKhauThu-2026");
    service.accounts().save(customer);
    String detail = "/offers/" + offer.id;
    mvc.perform(get("/login").param("next", detail))
        .andExpect(
            content()
                .string(
                    org.hamcrest.Matchers.containsString(
                        "name=\"next\" value=\"" + detail + "\"")));
    mvc.perform(get("/register").param("next", "//evil.example"))
        .andExpect(
            content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("evil"))));
    for (String[] c :
        List.of(
            new String[] {detail, detail},
            new String[] {"//evil.example", "/"},
            new String[] {"/\\evil.example", "/"},
            new String[] {"https://evil.example", "/"}))
      mvc.perform(
              post("/login")
                  .with(csrf())
                  .param("username", customer.email)
                  .param("password", "MatKhauThu-2026")
                  .param("next", c[0]))
          .andExpect(redirectedUrl(c[1]));
    mvc.perform(
            post("/login")
                .with(csrf())
                .param("username", customer.email)
                .param("password", "sai-mat-khau")
                .param("next", "/cart"))
        .andExpect(redirectedUrl("/login?error&next=/cart"));
    mvc.perform(
            post("/register")
                .with(csrf())
                .param("fullName", "Khách mới")
                .param("email", UUID.randomUUID() + "@test.vn")
                .param("password", "MatKhauThu-2026")
                .param("next", detail))
        .andExpect(redirectedUrl("/login?registered&next=" + detail));
    mvc.perform(
            post("/register")
                .with(csrf())
                .param("fullName", "Khách mới")
                .param("email", UUID.randomUUID() + "@test.vn")
                .param("password", "MatKhauThu-2026")
                .param("next", "//evil.example"))
        .andExpect(redirectedUrl("/login?registered"));
  }

  @Test
  void navigationMarksCurrentCategoryAndKeepsItOnDetail() throws Exception {
    var cases = new java.util.LinkedHashMap<String, String>();
    for (String kind : List.of("COMBO", "TOUR", "BUS", "ROOM"))
      cases.put("/explore?kind=" + kind, "/explore?kind=" + kind);
    cases.put("/offers/" + offer.id, "/explore?kind=TOUR");
    cases.put("/blog", "/blog");
    cases.put("/", "");
    for (var entry : cases.entrySet()) {
      String html = mvc.perform(get(entry.getKey())).andExpect(status().isOk())
          .andReturn().getResponse().getContentAsString();
      String nav = html.substring(html.indexOf("<nav class=\"desktop-nav\""));
      nav = nav.substring(0, nav.indexOf("</nav>"));
      var matcher = java.util.regex.Pattern.compile("<a[^>]*href=\"([^\"]+)\"[^>]*aria-current=\"page\"").matcher(nav);
      if (entry.getValue().isEmpty()) assertFalse(matcher.find());
      else {
        assertTrue(matcher.find(), entry.getKey());
        assertEquals(entry.getValue(), matcher.group(1));
        assertFalse(matcher.find());
      }
    }
  }

  @Test
  void catalogRejectsInvalidRangesWithFriendlyErrorPage() throws Exception {
    mvc.perform(get("/explore").param("minPrice", "5000000").param("maxPrice", "1000000"))
        .andExpect(status().isBadRequest())
        .andExpect(view().name("error"))
        .andExpect(content().string(org.hamcrest.Matchers.containsString("Giá từ không được lớn hơn giá đến")));
    mvc.perform(get("/explore").param("from", "khong-phai-ngay"))
        .andExpect(status().isBadRequest())
        .andExpect(view().name("error"))
        .andExpect(content().string(org.hamcrest.Matchers.containsString("không hợp lệ")));
  }

  @Test
  void apiValidationReturnsStructuredVietnameseFieldErrors() throws Exception {
    String invalid =
        """
        {"title":"","kind":"TOUR","destination":"dalat","description":"Mô tả",
         "subtitle":"Ngắn","price":100000,"nights":1,"discountPercent":0,"active":true,
         "childPercent":75,"infantPercent":0}
        """;
    mvc.perform(
            post("/api/v1/admin/offers")
                .with(user("admin@uehvivu.vn").roles("ADMIN"))
                .with(csrf())
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content(invalid))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.field").value("title"))
        .andExpect(jsonPath("$.errors.title").value("Vui lòng nhập tên dịch vụ."));
  }

  @Test
  void busOperationsAreRequiredSavedAndShownToCustomers() throws Exception {
    var admin = user("admin@uehvivu.vn").roles("ADMIN");
    String missing =
        """
        {"title":"Xe kiểm thử","kind":"BUS","destination":"dalat","description":"Mô tả chuyến xe",
         "subtitle":"Một chiều","price":250000,"nights":0,"discountPercent":0,"active":true,
         "childPercent":75,"infantPercent":0,"departure":"TP. Hồ Chí Minh","transport":"Xe giường nằm"}
        """;
    mvc.perform(post("/api/v1/admin/offers").with(admin).with(csrf())
            .contentType("application/json").content(missing))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("điểm đón/trả")));

    String complete =
        """
        {"title":"Xe kiểm thử đầy đủ","kind":"BUS","destination":"dalat","description":"Mô tả chuyến xe",
         "subtitle":"Một chiều","price":250000,"nights":0,"discountPercent":0,"active":true,
         "childPercent":75,"infantPercent":0,"departure":"TP. Hồ Chí Minh","transport":"Xe giường nằm",
         "operatorName":"Nhà xe An Tâm","pickupPoint":"Bến xe Miền Đông mới","dropoffPoint":"Bến xe Đà Lạt",
         "departureTime":"22:30","arrivalTime":"05:45","baggagePolicy":"Một kiện tối đa 20 kg"}
        """;
    String response =
        mvc.perform(post("/api/v1/admin/offers").with(admin).with(csrf())
                .contentType("application/json").content(complete))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.departureTime").value("22:30"))
            .andExpect(jsonPath("$.pickupPoint").value("Bến xe Miền Đông mới"))
            .andReturn().getResponse().getContentAsString();
    long id = json.readTree(response).get("id").asLong();
    mvc.perform(get("/offers/" + id))
        .andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.containsString("Điểm đón, điểm trả và giờ chạy")))
        .andExpect(content().string(org.hamcrest.Matchers.containsString("Bến xe Miền Đông mới")))
        .andExpect(content().string(org.hamcrest.Matchers.containsString("22:30")));

    String partialCombo =
        """
        {"title":"Combo có xe thiếu lịch","kind":"COMBO","destination":"dalat","description":"Mô tả combo",
         "subtitle":"Combo kiểm thử","price":1250000,"nights":2,"discountPercent":0,"active":true,
         "childPercent":75,"infantPercent":0,"departure":"TP. Hồ Chí Minh","transport":"Xe và khách sạn",
         "departureTime":"06:30"}
        """;
    mvc.perform(post("/api/v1/admin/offers").with(admin).with(csrf())
            .contentType("application/json").content(partialCombo))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Thông tin vận chuyển")));

    String completeCombo =
        """
        {"title":"Combo có xe đầy đủ","kind":"COMBO","destination":"dalat","description":"Mô tả combo",
         "subtitle":"Combo kiểm thử","price":1250000,"nights":2,"discountPercent":0,"active":true,
         "childPercent":75,"infantPercent":0,"departure":"TP. Hồ Chí Minh","transport":"Xe và khách sạn",
         "operatorName":"UEHvivu Transfer","pickupPoint":"Nhà Văn hóa Thanh Niên","dropoffPoint":"Khách sạn Đà Lạt",
         "departureTime":"06:30","arrivalTime":"13:30","baggagePolicy":"Một kiện tối đa 20 kg"}
        """;
    String comboResponse =
        mvc.perform(post("/api/v1/admin/offers").with(admin).with(csrf())
                .contentType("application/json").content(completeCombo))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.departureTime").value("06:30"))
            .andReturn().getResponse().getContentAsString();
    long comboId = json.readTree(comboResponse).get("id").asLong();
    mvc.perform(get("/offers/" + comboId))
        .andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.containsString("THÔNG TIN XE ĐƯA ĐÓN")))
        .andExpect(content().string(org.hamcrest.Matchers.containsString("Nhà Văn hóa Thanh Niên")))
        .andExpect(content().string(org.hamcrest.Matchers.containsString("06:30")));
  }

  @Test
  void registrationRejectsMismatchedPasswordConfirmation() throws Exception {
    mvc.perform(
            post("/register")
                .with(csrf())
                .param("fullName", "Khách kiểm thử")
                .param("email", UUID.randomUUID() + "@test.vn")
                .param("password", "MatKhauThu-2026")
                .param("confirmPassword", "MatKhauKhac-2026"))
        .andExpect(redirectedUrl("/register"))
        .andExpect(flash().attribute("error", "Hai lần nhập mật khẩu không khớp."));
  }

  @Test
  void remainingPublicCustomerAndAdminEndpointsWorkEndToEnd() throws Exception {
    var customerAuth = user(customer.email).roles("CUSTOMER");
    var adminAuth = user("coverage-admin@uehvivu.vn").roles("ADMIN");
    Account admin = new Account();
    admin.email = "coverage-admin@uehvivu.vn";
    admin.fullName = "Coverage Admin";
    admin.password = "unused";
    admin.role = "ADMIN";
    service.accounts().save(admin);

    mvc.perform(get("/api/v1/offers").param("kind", "TOUR").param("size", "5"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.items").isArray());
    mvc.perform(get("/api/v1/offers/" + offer.id))
        .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(offer.id));

    String bookingBody = json.writeValueAsString(input(offer.id, 1, UUID.randomUUID().toString()));
    String created =
        mvc.perform(post("/api/v1/bookings").with(customerAuth).with(csrf())
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(bookingBody))
            .andExpect(status().isCreated()).andExpect(header().string("Location", org.hamcrest.Matchers.containsString("/api/v1/bookings/")))
            .andReturn().getResponse().getContentAsString();
    long bookingId = json.readTree(created).get("id").asLong();
    mvc.perform(get("/api/v1/bookings").with(customerAuth)).andExpect(status().isOk());
    mvc.perform(get("/api/v1/bookings/" + bookingId).with(customerAuth))
        .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(bookingId));
    mvc.perform(get("/api/v1/bookings/" + bookingId + "/items").with(customerAuth))
        .andExpect(status().isOk()).andExpect(jsonPath("$[0].title").value(offer.title));
    mvc.perform(post("/api/v1/bookings/" + bookingId + "/simulated-payments")
            .with(customerAuth).with(csrf()).contentType(org.springframework.http.MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(new PaymentInput("SUCCESS", UUID.randomUUID().toString()))))
        .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED"));
    mvc.perform(post("/api/v1/bookings/" + bookingId + "/cancellations").with(customerAuth).with(csrf()))
        .andExpect(status().isOk()).andExpect(jsonPath("$.paymentStatus").value("REFUND_REQUESTED"));
    mvc.perform(post("/api/v1/admin/bookings/" + bookingId + "/refund-confirmations").with(adminAuth).with(csrf()))
        .andExpect(status().isOk()).andExpect(jsonPath("$.paymentStatus").value("REFUNDED"));

    String resourceBody = json.writeValueAsString(new ResourceInput("Tài nguyên coverage", "TOUR", "dalat", 1, BigDecimal.ZERO));
    String resourceResponse =
        mvc.perform(post("/api/v1/admin/resources").with(adminAuth).with(csrf())
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(resourceBody))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
    long resourceId = json.readTree(resourceResponse).get("id").asLong();
    mvc.perform(put("/api/v1/admin/resources/" + resourceId).with(adminAuth).with(csrf())
            .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(new ResourceInput("Tài nguyên coverage đã sửa", "TOUR", "dalat", 2, BigDecimal.ZERO))))
        .andExpect(status().isOk()).andExpect(jsonPath("$.capacityPerUnit").value(2));

    LocalDate rangeFrom = day.plusDays(1), rangeTo = day.plusDays(2);
    mvc.perform(put("/api/v1/admin/stock-ranges").with(adminAuth).with(csrf())
            .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(new StockRangeInput(resourceId, rangeFrom, rangeTo, 8))))
        .andExpect(status().isOk()).andExpect(jsonPath("$.updated").value(2));
    mvc.perform(get("/api/v1/admin/stocks").with(adminAuth).param("from", rangeFrom.toString()).param("to", rangeTo.toString()))
        .andExpect(status().isOk()).andExpect(jsonPath("$").isArray())
        .andExpect(content().string(org.hamcrest.Matchers.containsString("\"resourceId\":" + resourceId)));
    mvc.perform(put("/api/v1/admin/stocks").with(adminAuth).with(csrf())
            .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(new StockInput(resourceId, rangeFrom, 9))))
        .andExpect(status().isOk()).andExpect(jsonPath("$.capacity").value(9));

    mvc.perform(put("/api/v1/admin/offers/" + offer.id + "/components").with(adminAuth).with(csrf())
            .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(List.of(new ComponentInput(resource.id, 0, 1, "GUEST")))))
        .andExpect(status().isOk()).andExpect(jsonPath("$[0].resourceId").value(resource.id));
    mvc.perform(get("/api/v1/admin/offers/" + offer.id + "/components").with(adminAuth))
        .andExpect(status().isOk()).andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)));
    var itinerary = List.of(new ItineraryInput(1, "Ngày đầu", "Trưa, tối", "Nội dung kiểm thử"));
    mvc.perform(put("/api/v1/admin/offers/" + offer.id + "/itinerary").with(adminAuth).with(csrf())
            .contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(json.writeValueAsString(itinerary)))
        .andExpect(status().isOk()).andExpect(jsonPath("$[0].dayNo").value(1));
    mvc.perform(get("/api/v1/admin/offers/" + offer.id + "/itinerary").with(adminAuth))
        .andExpect(status().isOk()).andExpect(jsonPath("$[0].title").value("Ngày đầu"));

    Booking completable = create(1);
    service.pay(completable.id, admin.email, new PaymentInput("SUCCESS", UUID.randomUUID().toString()), true);
    completable = service.bookings().findById(completable.id).orElseThrow();
    completable.startDate = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).minusDays(completable.nights + 1L);
    service.bookings().save(completable);
    mvc.perform(post("/api/v1/admin/bookings/" + completable.id + "/completions").with(adminAuth).with(csrf()))
        .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"));
  }
}
