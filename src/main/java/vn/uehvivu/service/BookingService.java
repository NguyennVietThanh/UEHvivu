package vn.uehvivu.service;

import java.time.*;
import java.util.*;
import java.security.SecureRandom;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.uehvivu.domain.*;
import vn.uehvivu.repository.*;
import vn.uehvivu.web.Dtos.*;

@Service
public class BookingService {
  @org.springframework.beans.factory.annotation.Autowired private BankTransfer bankTransfer;
  public Map<String,String> bankDetails(Booking b){return bankTransfer.details(b);}

  @Transactional
  public Booking reportTransfer(Long id,String email){
    var b=bookings.lock(id).orElseThrow(()->new Problem(404,"Không có đơn"));
    authorize(b,email,true);
    return reportTransfer(b,email);
  }
  @Transactional
  public Booking reportTransferGuest(Long id){
    var b=bookings.lock(id).orElseThrow(()->new Problem(404,"Không có đơn"));
    if(b.accountId!=null)throw new Problem(404,"Không tìm thấy đơn");
    return reportTransfer(b,b.contactEmail);
  }
  private Booking reportTransfer(Booking b,String actor){
    if(!bankTransfer.ready())throw new Problem(409,"Chưa cấu hình tài khoản nhận tiền.");
    if(!b.status.equals("PENDING_PAYMENT") || !b.expiresAt.isAfter(now()))
      throw new Problem(409,"Đơn không còn trong thời gian thanh toán. Nếu đã chuyển tiền, hãy liên hệ hỗ trợ để đối soát.");
    if(b.paymentStatus.equals("AWAITING_REVIEW"))return b;
    b.paymentStatus="AWAITING_REVIEW";
    history(b,actor,"Khách báo đã chuyển khoản; chờ admin kiểm tra giao dịch thực tế. Chưa xác nhận nhận tiền.");
    return bookings.save(b);
  }
  @jakarta.persistence.PersistenceContext private jakarta.persistence.EntityManager em;
  @org.springframework.beans.factory.annotation.Autowired private org.springframework.context.ApplicationEventPublisher events;
  public final BookingRepository bookings;
  public final AllocationRepository allocations;
  public final PaymentRepository payments;
  public final HistoryRepository histories;
  public final AccountRepository accounts;
  private final CatalogService catalog;
  private final BookingItemRepository items;
  private final BookingTravelerRepository travelers;
  private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
  private static final SecureRandom GUEST_RANDOM = new SecureRandom();
  private static final char[] GUEST_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();

  public List<BookingItem> items(Long id) {
    return items.findByBookingIdOrderByIdAsc(id);
  }

  @Value("${app.hold-minutes}")
  int holdMinutes;

  @Value("${app.demo-payments}")
  boolean demoPayments;

  public BookingService(
      BookingRepository b,
      AllocationRepository a,
      PaymentRepository p,
      HistoryRepository h,
      AccountRepository u,
      CatalogService c,
      BookingItemRepository items,
      BookingTravelerRepository travelers,
      org.springframework.security.crypto.password.PasswordEncoder passwordEncoder) {
    this.items = items;
    this.travelers = travelers;
    this.passwordEncoder = passwordEncoder;
    bookings = b;
    allocations = a;
    payments = p;
    histories = h;
    accounts = u;
    catalog = c;
  }

  public BookingRepository bookings() {
    return bookings;
  }

  public AllocationRepository allocations() {
    return allocations;
  }

  public PaymentRepository payments() {
    return payments;
  }

  public HistoryRepository histories() {
    return histories;
  }

  public AccountRepository accounts() {
    return accounts;
  }

  public LocalDateTime now() {
    return LocalDateTime.now(ZoneOffset.UTC);
  }

  public Page<Booking> search(BookingFilter f, int page, int size) {
    if (f.from() != null && f.to() != null && f.to().isBefore(f.from()))
      throw new Problem(400, "Ngày kết thúc phải từ ngày bắt đầu trở đi");
    String text = f.text() == null ? "" : f.text().trim().toLowerCase(Locale.ROOT);
    var sort =
        f.byStartDate()
            ? Sort.by(Sort.Order.asc("startDate"), Sort.Order.asc("id"))
            : Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
    return Pages.clamped(
        page,
        p ->
            bookings.search(
                text,
                f.status(),
                f.payment(),
                f.from(),
                f.to(),
                f.samples(),
                PageRequest.of(p, size, sort)));
  }

  /** A customer's own bookings, newest first. */
  public Page<Booking> mine(String email, int page, int size) {
    Long accountId = account(email).id;
    return Pages.clamped(
        page,
        p ->
            bookings.findByAccountId(
                accountId,
                PageRequest.of(p, size, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")))));
  }

  public Map<Long, String> emails(Collection<Long> accountIds) {
    var result = new HashMap<Long, String>();
    accounts.findAllById(accountIds.stream().filter(Objects::nonNull).distinct().toList())
        .forEach(a -> result.put(a.id, a.email));
    return result;
  }

  public Account account(String email) {
    return accounts.findByEmail(email).orElseThrow(() -> new Problem(401, "Vui lòng đăng nhập"));
  }

  public Booking owned(Long id, String email) {
    Booking b = bookings.findById(id).orElseThrow(() -> new Problem(404, "Không tìm thấy đơn"));
    authorize(b, email, false);
    return b;
  }

  /** The owner and administrators may see and change a booking; customer-care staff may only see it. */
  private void authorize(Booking b, String email, boolean change) {
    var a = account(email);
    boolean allowed = Objects.equals(b.accountId,a.id) || a.role.equals("ADMIN") || (!change && a.role.equals("STAFF"));
    if (!allowed) throw new Problem(404, "Không tìm thấy đơn");
  }

  @Transactional
  public Booking create(CreateBooking in, String email) {
    return createCart(
        new CartInput(
            List.of(
                new Selection(
                    in.offerId(),
                    in.date(),
                    in.guests(),
                    in.rooms(),
                    in.endDate(),
                    in.children(),
                    in.infants())),
            in.contactName(),
            in.phone(),
            in.requestKey(),
            in.travelers(),
            in.email()),
        email);
  }

  @Transactional
  public Booking createCart(CartInput in, String email) {
    if (in.items() == null || in.items().isEmpty() || in.items().size() > 10)
      throw new Problem(400, "Giỏ phải có từ 1 đến 10 dịch vụ");
    Account user=email==null?null:account(email);
    String contactEmail=user==null?Objects.toString(in.email(),"").trim().toLowerCase(Locale.ROOT):user.email;
    if(user==null && (contactEmail.isBlank() || contactEmail.length()>254 || !contactEmail.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")))
      throw new Problem(400,"Vui lòng nhập email hợp lệ để nhận và tra cứu đơn");
    String key = (user==null?"guest:":user.id+":") + in.requestKey();
    // Lock signed-in accounts for idempotency even when retries contain different offer IDs.
    if(user!=null)em.find(Account.class,user.id,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
    var existing = bookings.findByRequestKey(key);
    if (existing.isPresent()) return existing.get();
    checkTravelers(in);
    in.items().stream()
        .map(Selection::offerId)
        .distinct()
        .sorted()
        .forEach(
            id ->
                catalog.offers().lock(id).orElseThrow(() -> new Problem(404, "Không có dịch vụ")));
    var quotes = new ArrayList<Quote>();
    var selectedOffers = new ArrayList<Offer>();
    var needs = new TreeMap<Long, Integer>();
    LocalDate first = null, last = null;
    for (var s : in.items()) {
      var o = catalog.offer(s.offerId());
      selectedOffers.add(o);
      var quote = catalog.quote(s);
      quotes.add(quote);
      for (var n : catalog.needs(o, s)) needs.merge(n.stockId(), n.quantity(), Integer::sum);
      if (first == null || s.date().isBefore(first)) first = s.date();
      var end = s.date().plusDays(quote.nights());
      if (last == null || end.isAfter(last)) last = end;
    }
    for (var entry : needs.entrySet()) {
      var stock = catalog.stocks().lock(entry.getKey()).orElseThrow();
      em.refresh(stock, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
      if (stock.capacity - stock.reserved < entry.getValue())
        throw new Problem(409, "Tổng số chỗ trong giỏ vượt công suất ngày " + stock.serviceDate);
      stock.reserved += entry.getValue();
      catalog.stocks().save(stock);
    }
    var b = new Booking();
    b.reference =
        "UV-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    b.requestKey = key;
    b.accountId = user==null?null:user.id;
    b.contactEmail = contactEmail;
    if(user==null){
      b.guestAccessCode=newGuestAccessCode();
      b.guestAccessHash=passwordEncoder.encode(b.guestAccessCode);
    }
    b.offerId = selectedOffers.getFirst().id;
    b.offerTitle =
        in.items().size() == 1
            ? selectedOffers.getFirst().title
            : "Hành trình gồm " + in.items().size() + " dịch vụ";
    b.startDate = first;
    b.nights = (int) java.time.temporal.ChronoUnit.DAYS.between(first, last);
    b.guests = in.items().stream().mapToInt(Selection::guests).max().orElse(1);
    b.rooms = in.items().stream().mapToInt(Selection::rooms).max().orElse(1);
    b.contactName = in.contactName();
    b.phone = in.phone();
    b.total =
        quotes.stream()
            .map(Quote::total)
            .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
    b.status = "PENDING_PAYMENT";
    b.paymentStatus = "PENDING";
    b.createdAt = now();
    b.expiresAt = b.createdAt.plusMinutes(holdMinutes);
    b.policySnapshot =
        "Giữ chỗ " + holdMinutes + " phút. Đơn chờ thanh toán được hủy trước ngày sử dụng dịch vụ đầu tiên. "
            + "Đơn đã xác nhận có thể gửi yêu cầu hủy trước ngày khởi hành; số tiền hoàn và thời "
            + "gian xử lý phụ thuộc điều kiện dịch vụ và kết quả đối soát.";
    b.priceSnapshot =
        "Đơn gồm "
            + in.items().size()
            + " dịch vụ. Giá và số lượng của từng dòng được lưu tại thời điểm đặt.";
    bookings.saveAndFlush(b);
    for (int index = 0; index < in.items().size(); index++) {
      var s = in.items().get(index);
      var o = selectedOffers.get(index);
      var q = quotes.get(index);
      var item = new BookingItem();
      item.bookingId = b.id;
      item.offerId = o.id;
      item.title = o.title;
      item.startDate = s.date();
      item.guests = s.guests();
      item.children = s.children();
      item.infants = s.infants();
      item.rooms = (o.kind.equals("ROOM") || o.kind.equals("COMBO")) ? s.rooms() : 0;
      item.nights = q.nights();
      item.endDate = s.date().plusDays(q.nights());
      item.total = q.total();
      item.priceSnapshot =
          "Trước ưu đãi: "
              + Format.vnd(q.subtotal())
              + "; ưu đãi: "
              + Format.vnd(q.discount())
              + "; tổng: "
              + Format.vnd(q.total())
              + ".";
      items.save(item);
    }
    for (var t : in.travelers()) {
      var traveler = new BookingTraveler();
      traveler.bookingId = b.id;
      traveler.fullName = t.fullName().trim();
      traveler.ageGroup = t.ageGroup();
      travelers.save(traveler);
    }
    for (var entry : needs.entrySet()) {
      var a = new Allocation();
      a.bookingId = b.id;
      a.stockId = entry.getKey();
      a.quantity = entry.getValue();
      allocations.save(a);
    }
    history(
        b, contactEmail, "Tạo đơn " + in.items().size() + " dịch vụ, giữ chỗ " + holdMinutes + " phút");
    events.publishEvent(new BookingMail.Event(BookingMail.Kind.BOOKED, b.id, b.guestAccessCode));
    return b;
  }

  public Booking guestLookup(String reference,String phone,String accessCode){
    String ref=Objects.toString(reference,"").trim().toUpperCase(Locale.ROOT);
    String digits=phoneDigits(phone);
    if(!ref.matches("UV-[A-F0-9]{16}") || digits.length()<9)
      throw new Problem(404,"Không tìm thấy đơn phù hợp");
    var b=bookings.findByReferenceIgnoreCase(ref).orElseThrow(()->new Problem(404,"Không tìm thấy đơn phù hợp"));
    if(b.accountId!=null || !phoneDigits(b.phone).equals(digits))throw new Problem(404,"Không tìm thấy đơn phù hợp");
    String code=Objects.toString(accessCode,"").trim().toUpperCase(Locale.ROOT);
    if(b.guestAccessHash!=null && !passwordEncoder.matches(code,b.guestAccessHash))
      throw new Problem(404,"Không tìm thấy đơn phù hợp");
    b.guestAccessCode=code;
    return b;
  }

  private static String newGuestAccessCode(){
    var code=new StringBuilder(8);
    for(int i=0;i<8;i++)code.append(GUEST_ALPHABET[GUEST_RANDOM.nextInt(GUEST_ALPHABET.length)]);
    return code.toString();
  }

  /** Links only guest orders already verified in this browser and owned by the same email. */
  @Transactional
  public Set<Long> claimVerifiedGuests(String email,Collection<Long> verifiedIds){
    if(verifiedIds==null||verifiedIds.isEmpty())return Set.of();
    var owner=account(email);
    var claimed=new HashSet<Long>();
    for(Long id:verifiedIds){
      var b=bookings.lock(id).orElse(null);
      if(b!=null && b.accountId==null && b.contactEmail.equalsIgnoreCase(owner.email)){
        b.accountId=owner.id;
        bookings.save(b);
        history(b,owner.email,"Đã liên kết đơn khách vãng lai vào tài khoản sau khi xác minh");
        claimed.add(id);
      }
    }
    return claimed;
  }

  public Booking guest(Long id){
    var b=bookings.findById(id).orElseThrow(()->new Problem(404,"Không tìm thấy đơn"));
    if(b.accountId!=null)throw new Problem(404,"Không tìm thấy đơn");
    return b;
  }

  /** The digits of a phone number, with Viet Nam's +84 / 84 / 0084 written as the leading 0, so "+84 901 234 567" matches "0901234567". */
  static String phoneDigits(String value){
    String d=Objects.toString(value,"").replaceAll("\\D","");
    if(d.startsWith("0084"))d=d.substring(2);
    if(d.startsWith("84")&&d.length()==11)return "0"+d.substring(2);
    if(d.startsWith("840")&&d.length()==12)return d.substring(2);
    return d;
  }

  /**
   * The traveler list is the whole group: it must hold exactly as many adults, children and
   * infants as the largest line of the order needs.
   */
  private static void checkTravelers(CartInput in) {
    int adults = 0, children = 0, infants = 0;
    for (var s : in.items()) {
      adults = Math.max(adults, s.guests() - s.children());
      children = Math.max(children, s.children());
      infants = Math.max(infants, s.infants());
    }
    var listed = in.travelers() == null ? List.<TravelerInput>of() : in.travelers();
    var count = new HashMap<String, Integer>();
    for (var t : listed) count.merge(t.ageGroup(), 1, Integer::sum);
    if (count.getOrDefault("ADULT", 0) > adults
        || count.getOrDefault("CHILD", 0) > children
        || count.getOrDefault("INFANT", 0) > infants)
      throw new Problem(
          400,
          "Danh sách không được vượt quá "
              + adults
              + " người lớn, "
              + children
              + " trẻ em và "
              + infants
              + " em bé trong danh sách hành khách");
  }

  public List<BookingTraveler> travelers(Long bookingId) {
    return travelers.findByBookingIdOrderByIdAsc(bookingId);
  }

  @Transactional
  public List<BookingTraveler> updateTravelers(Long id,String email,List<TravelerInput> list){
    var b=bookings.lock(id).orElseThrow(()->new Problem(404,"Không có đơn"));
    authorize(b,email,true);
    if(!Set.of("PENDING_PAYMENT","CONFIRMED").contains(b.status) || !b.startDate.isAfter(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))) || (b.status.equals("PENDING_PAYMENT")&&!b.expiresAt.isAfter(now())))
      throw new Problem(409,"Đơn không còn cho phép sửa hành khách. Vui lòng liên hệ hỗ trợ.");
    var lines=items(id);
    var limits=Map.of("ADULT",lines.stream().mapToInt(i->i.guests-i.children).max().orElse(b.guests),"CHILD",lines.stream().mapToInt(i->i.children).max().orElse(0),"INFANT",lines.stream().mapToInt(i->i.infants).max().orElse(0));
    if(list==null||list.size()>40)throw new Problem(400,"Danh sách tối đa 40 người.");
    var counts=new HashMap<String,Integer>();
    for(var t:list){
      if(t==null||t.fullName()==null||t.fullName().isBlank()||t.fullName().length()>100||!limits.containsKey(t.ageGroup()))throw new Problem(400,"Thông tin hành khách không hợp lệ.");
      if(counts.merge(t.ageGroup(),1,Integer::sum)>limits.get(t.ageGroup()))throw new Problem(400,"Danh sách vượt số lượng khách đã đặt.");
    }
    travelers.deleteAll(travelers(id));
    for(var t:list){var row=new BookingTraveler();row.bookingId=id;row.fullName=t.fullName().trim();row.ageGroup=t.ageGroup();travelers.save(row);}
    history(b,email,"Cập nhật danh sách hành khách: "+list.size()+" người đã cung cấp tên.");
    return travelers(id);
  }

  void history(Booking b, String actor, String message) {
    History h = new History();
    h.bookingId = b.id;
    h.actor = actor;
    h.message = message;
    h.createdAt = now();
    histories.save(h);
  }

  private void release(Booking b) {
    for (var a : allocations.findByBookingIdOrderByStockIdAsc(b.id)) {
      if (!a.released) {
        var s = catalog.stocks().lock(a.stockId).orElseThrow();
        em.refresh(s, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        if (s.reserved < a.quantity)
          throw new IllegalStateException("Inventory invariant violated");
        s.reserved -= a.quantity;
        catalog.stocks().save(s);
        a.released = true;
        allocations.save(a);
      }
    }
  }

  @Transactional
  public Booking cancel(Long id, String email) {
    var b = bookings.lock(id).orElseThrow(() -> new Problem(404, "Không có đơn"));
    authorize(b, email, true);
    return cancel(b,email);
  }

  @Transactional
  public Booking cancelGuest(Long id){
    var b=bookings.lock(id).orElseThrow(()->new Problem(404,"Không có đơn"));
    if(b.accountId!=null)throw new Problem(404,"Không tìm thấy đơn");
    return cancel(b,b.contactEmail);
  }

  private Booking cancel(Booking b,String actor){
    if (b.status.equals("CANCELLED") || b.status.equals("EXPIRED")) return b;
    if (b.status.equals("COMPLETED")
        || !b.startDate.isAfter(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))))
      throw new Problem(409, "Đã qua thời hạn hủy, vui lòng liên hệ hỗ trợ");
    release(b);
    b.status = "CANCELLED";
    if (b.paymentStatus.equals("SUCCEEDED")) b.paymentStatus = "REFUND_REQUESTED";
    history(b, actor, "Hủy đơn; hoàn tiền nếu có cần đối soát");
    events.publishEvent(new BookingMail.Event(BookingMail.Kind.CANCELLED, b.id, null));
    return bookings.save(b);
  }

  @Transactional
  public Booking expire(Long id) {
    var b = bookings.lock(id).orElseThrow();
    if (b.status.equals("PENDING_PAYMENT") && !b.expiresAt.isAfter(now())) {
      release(b);
      b.status = "EXPIRED";
      history(b, "SYSTEM", "Hết thời gian giữ chỗ");
    }
    return bookings.save(b);
  }

  @Transactional
  public Booking pay(Long id, String email, PaymentInput input, boolean manual) {
    if (!manual && !demoPayments)
      throw new Problem(409, "Thanh toán mô phỏng không được bật ở môi trường này");
    var b = bookings.lock(id).orElseThrow(() -> new Problem(404, "Không có đơn"));
    authorize(b, email, true);
    if (manual && !account(email).role.equals("ADMIN")) throw new Problem(403, "Không có quyền");
    String event = b.id + ":" + input.eventKey();
    if (payments.findByEventKey(event).isPresent()) return b;
    if (!b.status.equals("PENDING_PAYMENT")) throw new Problem(409, "Đơn không còn chờ thanh toán");
    if (!b.expiresAt.isAfter(now())) {
      release(b);
      b.status = "EXPIRED";
      history(b, "SYSTEM", "Thanh toán đến sau thời hạn; không nhận tiền mô phỏng");
      return bookings.save(b);
    }
    Payment p = new Payment();
    p.bookingId = b.id;
    p.eventKey = event;
    p.amount = b.total;
    p.method = manual ? "MANUAL" : "SIMULATED";
    p.status = input.outcome().equals("SUCCESS") ? "SUCCEEDED" : "FAILED";
    p.createdAt = now();
    payments.save(p);
    if (p.status.equals("SUCCEEDED")) {
      b.status = "CONFIRMED";
      b.paymentStatus = "SUCCEEDED";
      events.publishEvent(new BookingMail.Event(BookingMail.Kind.PAID, b.id, null));
    } else b.paymentStatus = "FAILED";
    history(b, email, (manual ? "Đối soát thủ công: " : "Mô phỏng thanh toán: ") + p.status);
    return bookings.save(b);
  }

  @Transactional
  public Booking refund(Long id, String actor) {
    if (!account(actor).role.equals("ADMIN")) throw new Problem(403, "Không có quyền");
    var b = bookings.lock(id).orElseThrow(() -> new Problem(404, "Không có đơn"));
    if (!b.paymentStatus.equals("REFUND_REQUESTED"))
      throw new Problem(409, "Đơn không chờ hoàn tiền");
    b.paymentStatus = "REFUNDED";
    history(b, actor, "Ghi nhận đã đối soát hoàn tiền; hệ thống không chuyển tiền");
    events.publishEvent(new BookingMail.Event(BookingMail.Kind.REFUNDED, b.id, null));
    return bookings.save(b);
  }

  @Transactional
  public Booking complete(Long id, String actor) {
    if (!account(actor).role.equals("ADMIN")) throw new Problem(403, "Không có quyền");
    var b = bookings.lock(id).orElseThrow(() -> new Problem(404, "Không có đơn"));
    if (!b.status.equals("CONFIRMED")
        || !b.startDate.plusDays(b.nights).isBefore(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))))
      throw new Problem(409, "Chỉ hoàn tất sau ngày kết thúc dịch vụ");
    b.status = "COMPLETED";
    history(b, actor, "Hoàn tất dịch vụ");
    return bookings.save(b);
  }
}
