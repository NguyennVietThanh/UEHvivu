package vn.uehvivu.config;

import java.math.BigDecimal;
import java.time.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.uehvivu.domain.*;
import vn.uehvivu.repository.*;

@Component
public class DemoData implements CommandLineRunner {
  private final AccountRepository accounts;
  private final OfferRepository offers;
  private final ResourceRepository resources;
  private final ComponentRepository parts;
  private final StockRepository stocks;
  private final RoomRateRepository rates;
  private final PasswordEncoder encoder;

  @Value("${app.seed}")
  boolean seed;

  @Value("${app.admin-password}")
  String adminPassword;

  public DemoData(
      AccountRepository a,
      OfferRepository o,
      ResourceRepository r,
      ComponentRepository p,
      StockRepository s,
      RoomRateRepository rr,
      PasswordEncoder e) {
    accounts = a;
    offers = o;
    resources = r;
    parts = p;
    stocks = s;
    rates = rr;
    encoder = e;
  }

  @Override
  @Transactional
  public void run(String... args) {
    if (!seed) return;
    if (accounts.findByEmail("admin@uehvivu.vn").isEmpty()) {
      if (adminPassword.length() < 12)
        throw new IllegalStateException(
            "Set ADMIN_PASSWORD with at least 12 characters before seeding");
      Account a = new Account();
      a.email = "admin@uehvivu.vn";
      a.password = encoder.encode(adminPassword);
      a.fullName = "Quản trị UEHvivu";
      a.role = "ADMIN";
      accounts.save(a);
    }
    // V8 inserts the domestic tour catalog before this application seeder runs. Seed the original
    // bookable combo/room/bus set per destination instead of returning merely because V8 already
    // created some offers. The existence check keeps upgrades and repeated starts idempotent.
    if (!offers.existsByKindAndDestination("COMBO", "dalat"))
      destination(
          "dalat",
          "Đà Lạt",
          "Chạm vào một Đà Lạt rất khác",
          "Săn mây Cầu Đất, dạo rừng thông và thưởng thức cà phê giữa cao nguyên.",
          890000,
          650000,
          2);
    if (!offers.existsByKindAndDestination("COMBO", "phuquoc"))
      destination(
          "phuquoc",
          "Phú Quốc",
          "Đi tìm mùa hè bất tận",
          "Khám phá bờ biển trong xanh, làng chài và hoàng hôn phía nam đảo. Xe trong gói là xe đưa"
              + " đón tại đảo; chưa bao gồm vé máy bay hoặc tàu ra đảo.",
          1250000,
          850000,
          2);
    if (!offers.existsByKindAndDestination("COMBO", "vungtau"))
      destination(
          "vungtau",
          "Vũng Tàu",
          "Một chút biển, một chút bình yên",
          "Đi bộ ven biển, khám phá ngọn hải đăng và tận hưởng cuối tuần gần thành phố.",
          590000,
          550000,
          1);
  }

  private Resource resource(String dest, String title, String kind, int cap, int price) {
    Resource r = new Resource();
    r.destination = dest;
    r.name = title;
    r.kind = kind;
    r.capacityPerUnit = cap;
    r.nightlyPrice = BigDecimal.valueOf(price);
    resources.save(r);
    for (int i = 0; i < 95; i++) {
      Stock s = new Stock();
      s.resourceId = r.id;
      s.serviceDate = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(i);
      s.capacity = kind.equals("ROOM") ? 12 : 24;
      s.reserved = 0;
      stocks.save(s);
      var night = s.serviceDate.getDayOfWeek();
      if (kind.equals("ROOM") && (night == DayOfWeek.FRIDAY || night == DayOfWeek.SATURDAY)) {
        // Sample weekend rate (+20%, rounded to 1.000 ₫); admins change it under "Lịch & tồn chỗ".
        RoomRate rate = new RoomRate();
        rate.resourceId = r.id;
        rate.rateDate = s.serviceDate;
        rate.price = BigDecimal.valueOf(Math.round(price * 1.2 / 1000) * 1000L);
        rates.save(rate);
      }
    }
    return r;
  }

  private Offer offer(
      String dest,
      String title,
      String kind,
      String sub,
      String desc,
      int price,
      int nights,
      int discount) {
    Offer o = new Offer();
    o.destination = dest;
    o.imageKey = dest;
    o.title = title;
    o.kind = kind;
    o.subtitle = sub;
    o.description = desc;
    o.price = BigDecimal.valueOf(price);
    o.nights = nights;
    o.discountPercent = discount;
    o.active = true;
    return offers.save(o);
  }

  private void part(Offer o, Resource r, int offset, int days) {
    vn.uehvivu.domain.Component c = new vn.uehvivu.domain.Component();
    c.offerId = o.id;
    c.resourceId = r.id;
    c.dayOffset = offset;
    c.durationDays = days;
    c.basis = r.kind.equals("ROOM") ? "ROOM" : "GUEST";
    parts.save(c);
  }

  private void destination(
      String dest, String name, String headline, String desc, int base, int nightly, int nights) {
    Resource tour = resource(dest, "Trải nghiệm " + name, "TOUR", 1, 0),
        out = resource(dest, "Xe đón · " + name, "BUS", 1, 0),
        back = resource(dest, "Xe về · " + name, "BUS", 1, 0),
        room = resource(dest, "Phòng đôi · " + name, "ROOM", 2, nightly);
    Offer combo =
        offer(
            dest,
            headline,
            "COMBO",
            (nights + 1) + " ngày " + nights + " đêm · Tour + xe + phòng",
            desc
                + " Giá cơ sở là tour và xe mỗi khách. Phòng tính riêng theo số phòng và số đêm"
                + " trong báo giá. Đối tác và lịch bán là dữ liệu dự kiến.",
            base,
            nights,
            8);
    part(combo, tour, 0, 1);
    part(combo, out, 0, 1);
    part(combo, back, nights, 1);
    part(combo, room, 0, nights);
    Offer t =
        offer(
            dest,
            "Một ngày khám phá " + name,
            "TOUR",
            "Trải nghiệm địa phương · Theo khách",
            desc + " Tour trải nghiệm một ngày, không bao gồm phòng và xe liên tỉnh.",
            base - 300000,
            0,
            0);
    part(t, tour, 0, 1);
    Offer b =
        offer(
            dest,
            dest.equals("phuquoc") ? "Xe đưa đón tại Phú Quốc" : "TP.HCM → " + name,
            "BUS",
            "Một chiều · Theo ghế",
            "Chuyến xe dự kiến. Lịch, nhà vận hành và điểm đón sẽ được xác nhận khi triển khai thực"
                + " tế. Không bao gồm lượt về.",
            150000,
            0,
            0);
    part(b, out, 0, 1);
    Offer r =
        offer(
            dest,
            "Một đêm an yên tại " + name,
            "ROOM",
            "Phòng đôi · 2 khách / phòng · Chọn số đêm",
            "Phòng đôi tiêu chuẩn tại cơ sở lưu trú dự kiến. Giá mỗi phòng mỗi đêm; nhận phòng"
                + " 14:00 và trả phòng 12:00 hôm sau.",
            nightly,
            1,
            0);
    part(r, room, 0, 1);
  }
}
