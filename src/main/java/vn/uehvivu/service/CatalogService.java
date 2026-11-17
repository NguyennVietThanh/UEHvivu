package vn.uehvivu.service;

import java.math.*;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.uehvivu.domain.*;
import vn.uehvivu.repository.*;
import vn.uehvivu.web.Dtos.*;

@Service
public class CatalogService {
  @jakarta.persistence.PersistenceContext private jakarta.persistence.EntityManager em;
  public final OfferRepository offers;
  public final ResourceRepository resources;
  public final ComponentRepository components;
  public final StockRepository stocks;
  public final RoomRateRepository rates;
  public final DestinationRepository destinations;
  public final ItineraryRepository itineraries;

  /** Longest room stay that can be booked in one line. */
  public static final int MAX_NIGHTS = 14;

  public CatalogService(
      OfferRepository o,
      ResourceRepository r,
      ComponentRepository c,
      StockRepository s,
      RoomRateRepository rr,
      DestinationRepository d,
      ItineraryRepository i) {
    offers = o;
    resources = r;
    components = c;
    stocks = s;
    rates = rr;
    destinations = d;
    itineraries = i;
  }

  public RoomRateRepository rates() {
    return rates;
  }

  public OfferRepository offers() {
    return offers;
  }

  public ResourceRepository resources() {
    return resources;
  }

  public ComponentRepository components() {
    return components;
  }

  public StockRepository stocks() {
    return stocks;
  }

  public Offer offer(Long id) {
    return offers
        .findById(id)
        .filter(o -> o.active)
        .orElseThrow(() -> new Problem(404, "Không tìm thấy dịch vụ"));
  }

  private static String orEmpty(String value) {
    return value == null ? "" : value.trim();
  }

  /** Offers on sale matching the filters, one page at a time; blank filters mean "any". */
  public Page<Offer> searchPage(
      String kind, String destination, String query, int page, int size) {
    return Pages.clamped(
        page,
        p ->
            offers.searchActive(
                orEmpty(kind),
                orEmpty(destination),
                orEmpty(query).toLowerCase(Locale.ROOT),
                PageRequest.of(p, size, Sort.by("id"))));
  }

  public List<Offer> search(String kind, String destination, String query) {
    return offers
        .searchActive(
            orEmpty(kind),
            orEmpty(destination),
            orEmpty(query).toLowerCase(Locale.ROOT),
            Pageable.unpaged(Sort.by("id")))
        .getContent();
  }

  public List<Destination> destinations() {
    return destinations.findAllByOrderBySortOrderAsc();
  }

  public Map<String, String> destinationLabels() {
    var labels = new LinkedHashMap<String, String>();
    for (var destination : destinations()) labels.put(destination.code, destination.name);
    return labels;
  }

  public List<ItineraryDay> itinerary(Long offerId) {
    return itineraries.findByOfferIdOrderByDayNoAsc(offerId);
  }

  public List<String> activeDepartures() {
    return offers.activeDepartures();
  }

  public boolean hasDestination(String code) {
    return destinations.existsById(code);
  }

  public Optional<Destination> destination(String code) {
    return destinations.findById(code);
  }

  public Page<Offer> catalogPage(
      String kind,
      String destination,
      String region,
      String departure,
      BigDecimal minPrice,
      BigDecimal maxPrice,
      String query,
      LocalDate from,
      LocalDate to,
      int page,
      int size) {
    BigDecimal low = minPrice == null || minPrice.signum() < 0 ? BigDecimal.ZERO : minPrice;
    BigDecimal high = maxPrice == null || maxPrice.signum() <= 0 ? new BigDecimal("999999999999") : maxPrice;
    LocalDate first = from == null ? LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")) : from;
    LocalDate last = to == null ? first.plusDays(365) : to;
    String dated = from == null && to == null ? "" : "yes";
    return Pages.clamped(
        page,
        p ->
            offers.catalog(
                orEmpty(kind),
                orEmpty(destination),
                orEmpty(region),
                orEmpty(departure),
                low,
                high,
                orEmpty(query).toLowerCase(Locale.ROOT),
                dated,
                first,
                last,
                PageRequest.of(p, size, Sort.by("id"))));
  }

  /** Every offer, including those no longer on sale, for the admin catalog. */
  /** Staff catalog page; kind and text may be null or blank for "any". */
  public Page<Offer> offerPage(String kind, String text, int page, int size) {
    String k = kind == null ? "" : kind, t = text == null ? "" : text.trim().toLowerCase();
    return Pages.clamped(page, p -> offers.staffSearch(k, t, PageRequest.of(p, size, Sort.by("id"))));
  }

  public Page<Resource> resourcePage(int page, int size) {
    return Pages.clamped(page, p -> resources.findAll(PageRequest.of(p, size, Sort.by("id"))));
  }

  public record Need(Long stockId, int quantity, String label) {}

  /**
   * Nights of the stay: the chosen check-out for room offers (check-out day is not a night), the
   * fixed package length for everything else.
   */
  public int nights(Offer offer, LocalDate date, LocalDate endDate) {
    if (!offer.kind.equals("ROOM")) {
      if (endDate != null) throw new Problem(400, "Chỉ dịch vụ phòng mới chọn ngày trả phòng");
      return offer.nights;
    }
    if (endDate == null) return Math.max(offer.nights, 1);
    long nights = java.time.temporal.ChronoUnit.DAYS.between(date, endDate);
    if (nights < 1 || nights > MAX_NIGHTS)
      throw new Problem(
          400, "Ngày trả phòng phải sau ngày nhận phòng, tối đa " + MAX_NIGHTS + " đêm");
    return (int) nights;
  }

  public List<Need> needs(Offer offer, Selection s) {
    LocalDate date = s.date();
    int guests = s.guests(), rooms = s.rooms();
    if (date == null
        || date.isBefore(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")))
        || date.isAfter(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(365)))
      throw new Problem(400, "Chọn ngày từ hôm nay đến 365 ngày tới");
    if (guests < 1 || guests > 20 || rooms < 1 || rooms > 10)
      throw new Problem(400, "Số khách hoặc phòng không hợp lệ");
    int adults = guests - s.children();
    if (s.children() < 0 || s.infants() < 0 || adults < 1 || s.infants() > adults)
      throw new Problem(400, "Cần ít nhất 1 người lớn; số em bé không vượt quá số người lớn");
    int stay = nights(offer, date, s.endDate());
    var parts = components.findByOfferIdOrderByIdAsc(offer.id);
    if (parts.isEmpty()) throw new Problem(409, "Dịch vụ chưa được cấu hình lịch bán");
    Map<Long, Need> needs = new TreeMap<>();
    for (var part : parts) {
      var resource = resources.findById(part.resourceId).orElseThrow();
      if (part.basis.equals("ROOM") && rooms * resource.capacityPerUnit < guests)
        throw new Problem(
            400,
            "Số phòng không đủ cho "
                + guests
                + " khách; mỗi phòng tối đa "
                + resource.capacityPerUnit
                + " khách");
      int qty = part.basis.equals("ROOM") ? rooms : guests;
      // A room offer holds its room for every night of the chosen stay; packages keep their plan.
      int days =
          offer.kind.equals("ROOM") && part.basis.equals("ROOM") ? stay : part.durationDays;
      for (int day = 0; day < days; day++) {
        LocalDate at = date.plusDays(part.dayOffset + day);
        Stock stock =
            stocks
                .findByResourceIdAndServiceDate(resource.id, at)
                .orElseThrow(
                    () -> new Problem(409, "Chưa có lịch bán: " + resource.name + " ngày " + Format.day(at)));
        Need old = needs.get(stock.id);
        needs.put(
            stock.id,
            new Need(stock.id, qty + (old == null ? 0 : old.quantity), resource.name + " · " + Format.day(at)));
      }
    }
    return new ArrayList<>(needs.values());
  }

  static BigDecimal percentOf(BigDecimal price, int percent) {
    return price
        .multiply(BigDecimal.valueOf(percent))
        .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
  }

  /** Price per room for each night from first; a room_rates row overrides the fallback. */
  Map<LocalDate, BigDecimal> nightlyPrices(
      Long resourceId, LocalDate first, int nights, BigDecimal fallback) {
    var prices = new LinkedHashMap<LocalDate, BigDecimal>();
    for (int i = 0; i < nights; i++) prices.put(first.plusDays(i), fallback);
    if (nights > 0)
      for (var rate :
          rates.findByResourceIdAndRateDateBetweenOrderByRateDateAsc(
              resourceId, first, first.plusDays(nights - 1))) prices.put(rate.rateDate, rate.price);
    return prices;
  }

  // One read-only transaction per quote: repeated id lookups (stocks, resources, offer) come from the
  // persistence context instead of new queries. Inside a booking transaction this simply joins it.
  @Transactional(readOnly = true)
  public Quote quote(Selection s) {
    Offer o = offer(s.offerId());
    return quote(o, s, needs(o, s));
  }

  /**
   * The price check behind the offer page: a day without a schedule is an ordinary answer (unavailable, with the
   * reason as the only detail), not an error. Booking still refuses such a day through needs().
   */
  @Transactional(readOnly = true)
  public Quote previewQuote(Selection s) {
    Offer o = offer(s.offerId());
    try {
      return quote(o, s, needs(o, s));
    } catch (Problem p) {
      if (p.status != 409) throw p;
      return new Quote(o.id, o.title, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, false, List.of(p.getMessage()),
          nights(o, s.date(), s.endDate()));
    }
  }

  private Quote quote(Offer o, Selection s, List<Need> needs) {
    int stay = nights(o, s.date(), s.endDate());
    var details = new ArrayList<String>();
    // Tour, bus and the tour + bus base of a combo are priced per guest: children and infants pay
    // the offer's share of the adult price. Rooms are priced per room, whoever sleeps in them.
    BigDecimal subtotal = BigDecimal.ZERO;
    if (!o.kind.equals("ROOM")) {
      int adults = s.guests() - s.children();
      var child = percentOf(o.price, o.childPercent);
      var infant = percentOf(o.price, o.infantPercent);
      subtotal =
          o.price
              .multiply(BigDecimal.valueOf(adults))
              .add(child.multiply(BigDecimal.valueOf(s.children())))
              .add(infant.multiply(BigDecimal.valueOf(s.infants())));
      details.add("Người lớn: " + adults + " × " + Format.vnd(o.price));
      if (s.children() > 0)
        details.add(
            "Trẻ em 2–11 tuổi: "
                + s.children()
                + " × "
                + Format.vnd(child)
                + " ("
                + o.childPercent
                + "%)");
      if (s.infants() > 0)
        details.add(
            "Em bé dưới 2 tuổi: "
                + s.infants()
                + " × "
                + Format.vnd(infant)
                + " ("
                + o.infantPercent
                + "%)");
    }
    boolean roomPriced = false;
    if (o.kind.equals("ROOM") || o.kind.equals("COMBO"))
      for (var part : components.findByOfferIdOrderByIdAsc(o.id))
        if (part.basis.equals("ROOM")) {
          var resource = resources.findById(part.resourceId).orElseThrow();
          boolean roomOffer = o.kind.equals("ROOM");
          var prices =
              nightlyPrices(
                  resource.id,
                  s.date().plusDays(part.dayOffset),
                  roomOffer ? stay : part.durationDays,
                  roomOffer ? o.price : resource.nightlyPrice);
          for (var night : prices.entrySet()) {
            subtotal = subtotal.add(night.getValue().multiply(BigDecimal.valueOf(s.rooms())));
            details.add(
                "Đêm "
                    + Format.night(night.getKey())
                    + ": "
                    + Format.vnd(night.getValue())
                    + " × "
                    + s.rooms()
                    + " phòng");
          }
          roomPriced = true;
        }
    if (o.kind.equals("ROOM") && !roomPriced)
      subtotal = o.price.multiply(BigDecimal.valueOf((long) s.rooms() * stay));
    BigDecimal discount =
        subtotal
            .multiply(BigDecimal.valueOf(o.discountPercent))
            .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
    boolean available = true;
    for (var n : needs) {
      var stock = stocks.findById(n.stockId).orElseThrow();
      if (stock.capacity - stock.reserved < n.quantity) available = false;
      details.add(
          n.label + ": " + n.quantity + " đơn vị; còn " + (stock.capacity - stock.reserved));
    }
    return new Quote(
        o.id, o.title, subtotal, discount, subtotal.subtract(discount), available, details, stay);
  }

  @Transactional
  public int setRoomRates(RoomRateInput input) {
    if (input.to().isBefore(input.from()) || input.to().isAfter(input.from().plusDays(94)))
      throw new Problem(400, "Khoảng ngày tối đa 95 ngày");
    var resource =
        resources
            .findById(input.resourceId())
            .orElseThrow(() -> new Problem(404, "Không có tài nguyên"));
    if (!resource.kind.equals("ROOM"))
      throw new Problem(400, "Chỉ đặt giá theo đêm cho tài nguyên phòng");
    var existing = new HashMap<LocalDate, RoomRate>();
    for (var rate :
        rates.findByResourceIdAndRateDateBetweenOrderByRateDateAsc(
            resource.id, input.from(), input.to())) existing.put(rate.rateDate, rate);
    int count = 0;
    for (var day = input.from(); !day.isAfter(input.to()); day = day.plusDays(1)) {
      if (!input.weekdays().contains(day.getDayOfWeek().getValue())) continue;
      var rate = existing.get(day);
      if (input.price() == null) {
        if (rate != null) rates.delete(rate);
      } else {
        if (rate == null) {
          rate = new RoomRate();
          rate.resourceId = resource.id;
          rate.rateDate = day;
        }
        rate.price = input.price();
        rates.save(rate);
      }
      count++;
    }
    return count;
  }

  public List<RoomRate> roomRates(Long resourceId, LocalDate from, LocalDate to) {
    if (to.isBefore(from) || to.isAfter(from.plusDays(94)))
      throw new Problem(400, "Khoảng ngày tối đa 95 ngày");
    return rates.findByResourceIdAndRateDateBetweenOrderByRateDateAsc(resourceId, from, to);
  }

  public Page<RoomRate> roomRatePage(
      Long resourceId, LocalDate from, LocalDate to, int page, int size) {
    if (to.isBefore(from) || to.isAfter(from.plusDays(94)))
      throw new Problem(400, "Khoảng ngày tối đa 95 ngày");
    return Pages.clamped(
        page,
        p ->
            rates.findByResourceIdAndRateDateBetween(
                resourceId, from, to, PageRequest.of(p, size, Sort.by("rateDate"))));
  }

  @Transactional
  public Offer save(Long id, OfferInput input) {
    if (!hasDestination(input.destination()))
      throw new Problem(400, "Điểm đến không tồn tại trong danh mục");
    Offer o =
        id == null
            ? new Offer()
            : offers.lock(id).orElseThrow(() -> new Problem(404, "Không tìm thấy dịch vụ"));
    o.title = input.title();
    o.kind = input.kind();
    o.destination = input.destination();
    if (o.imageKey == null || !o.imageKey.startsWith("upload")) o.imageKey = input.destination();
    o.description = input.description();
    o.subtitle = input.subtitle();
    o.price = input.price();
    o.nights = input.nights();
    o.discountPercent = input.discountPercent();
    o.active = input.active();
    o.childPercent = input.childPercent();
    o.infantPercent = input.infantPercent();
    if (input.departure() != null && !input.departure().isBlank()) o.departure = input.departure().trim();
    if (input.transport() != null && !input.transport().isBlank()) o.transport = input.transport().trim();
    o.badge = input.badge() == null ? "" : input.badge().trim();
    o.highlights = input.highlights() == null ? "" : input.highlights().strip();
    o.includes = input.includes() == null ? "" : input.includes().strip();
    o.excludes = input.excludes() == null ? "" : input.excludes().strip();
    o.operatorName = input.operatorName() == null ? "" : input.operatorName().trim();
    o.pickupPoint = input.pickupPoint() == null ? "" : input.pickupPoint().trim();
    o.dropoffPoint = input.dropoffPoint() == null ? "" : input.dropoffPoint().trim();
    o.departureTime = input.departureTime() == null ? "" : input.departureTime().trim();
    o.arrivalTime = input.arrivalTime() == null ? "" : input.arrivalTime().trim();
    o.baggagePolicy = input.baggagePolicy() == null ? "" : input.baggagePolicy().strip();
    boolean hasOperationDetails =
        !(o.operatorName.isBlank()
            && o.pickupPoint.isBlank()
            && o.dropoffPoint.isBlank()
            && o.departureTime.isBlank()
            && o.arrivalTime.isBlank()
            && o.baggagePolicy.isBlank());
    if ((o.kind.equals("BUS") || hasOperationDetails)
        && (o.operatorName.isBlank()
            || o.pickupPoint.isBlank()
            || o.dropoffPoint.isBlank()
            || o.departureTime.isBlank()
            || o.arrivalTime.isBlank()
            || o.baggagePolicy.isBlank()))
      throw new Problem(
          400,
          "Thông tin vận chuyển cần đủ nhà vận hành, điểm đón/trả, giờ đi/đến và hành lý");
    return offers.save(o);
  }

  @Transactional
  public List<ItineraryDay> replaceItinerary(Long offerId, List<ItineraryInput> inputs) {
    offers.lock(offerId).orElseThrow(() -> new Problem(404, "Không tìm thấy dịch vụ"));
    var dayNumbers = new HashSet<Integer>();
    for (var input : inputs)
      if (!dayNumbers.add(input.dayNo())) throw new Problem(400, "Số ngày trong lịch trình bị trùng");
    itineraries.deleteByOfferId(offerId);
    itineraries.flush();
    var result = new ArrayList<ItineraryDay>();
    for (var input : inputs.stream().sorted(Comparator.comparingInt(ItineraryInput::dayNo)).toList()) {
      var day = new ItineraryDay();
      day.offerId = offerId;
      day.dayNo = input.dayNo();
      day.title = input.title().trim();
      day.meals = input.meals() == null ? "" : input.meals().trim();
      day.body = input.body().strip();
      result.add(itineraries.save(day));
    }
    return result;
  }

  @Transactional
  public List<Component> replaceComponents(Long id, List<ComponentInput> inputs) {
    var offer = offers.lock(id).orElseThrow(() -> new Problem(404, "Không tìm thấy dịch vụ"));
    if (inputs.isEmpty() || inputs.size() > 12) throw new Problem(400, "Cần 1–12 thành phần");
    for (var input : inputs) {
      var r =
          resources
              .findById(input.resourceId())
              .orElseThrow(() -> new Problem(404, "Không có tài nguyên"));
      if (!r.destination.equals(offer.destination))
        throw new Problem(400, "Tài nguyên phải cùng điểm đến");
      if ((r.kind.equals("ROOM")) != input.basis().equals("ROOM"))
        throw new Problem(400, "Đơn vị tính không khớp tài nguyên");
    }
    components.deleteByOfferId(id);
    components.flush();
    var result = new ArrayList<Component>();
    for (var i : inputs) {
      var c = new Component();
      c.offerId = id;
      c.resourceId = i.resourceId();
      c.dayOffset = i.dayOffset();
      c.durationDays = i.durationDays();
      c.basis = i.basis();
      result.add(components.save(c));
    }
    return result;
  }

  @Transactional
  public Stock stock(StockInput input) {
    resources
        .findById(input.resourceId())
        .orElseThrow(() -> new Problem(404, "Không có tài nguyên"));
    var found = stocks.findByResourceIdAndServiceDate(input.resourceId(), input.date());
    Stock s = found.isPresent() ? stocks.lock(found.get().id).orElseThrow() : new Stock();
    if (s.id != null) em.refresh(s, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
    if (input.capacity() < s.reserved)
      throw new Problem(409, "Không thể giảm dưới số đã giữ hoặc đặt");
    s.resourceId = input.resourceId();
    s.serviceDate = input.date();
    s.capacity = input.capacity();
    return stocks.save(s);
  }

  @Transactional(readOnly = true)
  public CartQuote cartQuote(CartQuoteInput input) {
    var quotes = new ArrayList<Quote>();
    var quantities = new TreeMap<Long, Integer>();
    for (var s : input.items()) {
      Offer o = offer(s.offerId());
      var needs = needs(o, s);
      quotes.add(quote(o, s, needs));
      for (var n : needs) quantities.merge(n.stockId(), n.quantity(), Integer::sum);
    }
    boolean available =
        quantities.entrySet().stream()
            .allMatch(
                e -> {
                  var stock = stocks.findById(e.getKey()).orElseThrow();
                  return stock.capacity - stock.reserved >= e.getValue();
                });
    return new CartQuote(
        quotes,
        quotes.stream().map(Quote::total).reduce(BigDecimal.ZERO, BigDecimal::add),
        available);
  }

  @Transactional
  public Resource saveResource(Long id, ResourceInput input) {
    if (!hasDestination(input.destination()))
      throw new Problem(400, "Điểm đến không tồn tại trong danh mục");
    Resource resource =
        id == null
            ? new Resource()
            : resources.findById(id).orElseThrow(() -> new Problem(404, "Không có tài nguyên"));
    // Resource type and destination are immutable once created to preserve component meaning.
    if (id != null
        && (!resource.kind.equals(input.kind())
            || !resource.destination.equals(input.destination())))
      throw new Problem(
          409, "Không đổi loại hoặc điểm đến của tài nguyên đã tạo; hãy tạo tài nguyên mới");
    resource.name = input.name();
    resource.kind = input.kind();
    resource.destination = input.destination();
    resource.capacityPerUnit = input.capacityPerUnit();
    resource.nightlyPrice = input.kind().equals("ROOM") ? input.nightlyPrice() : BigDecimal.ZERO;
    return resources.save(resource);
  }

  @Transactional
  public int stockRange(StockRangeInput input) {
    if (input.to().isBefore(input.from()) || input.to().isAfter(input.from().plusDays(94)))
      throw new Problem(400, "Khoảng lịch tối đa 95 ngày");
    var resource =
        em.find(
            Resource.class, input.resourceId(), jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
    if (resource == null) throw new Problem(404, "Không có tài nguyên");
    int count = 0;
    for (var day = input.from(); !day.isAfter(input.to()); day = day.plusDays(1)) {
      stock(new StockInput(input.resourceId(), day, input.capacity()));
      count++;
    }
    return count;
  }
}
