package db.migration;

import java.math.BigDecimal;
import java.sql.*;
import java.time.*;
import java.util.*;

/** Adds one independently bookable bus and room offer for every domestic destination. */
public final class CompleteCatalog {
  private CompleteCatalog() {}

  record Details(String code, String name, String departure, int busPrice, int roomPrice) {}

  static final List<Details> SERVICES =
      List.of(
          new Details("hagiang", "Hà Giang", "Hà Nội", 350000, 650000),
          new Details("sapa", "Sa Pa", "Hà Nội", 320000, 850000),
          new Details("halong", "Hạ Long", "Hà Nội", 250000, 900000),
          new Details("ninhbinh", "Ninh Bình", "Hà Nội", 180000, 650000),
          new Details("hue", "Huế", "Đà Nẵng", 180000, 720000),
          new Details("danang", "Đà Nẵng – Hội An", "TP. Hồ Chí Minh", 520000, 950000),
          new Details("quynhon", "Quy Nhơn", "TP. Hồ Chí Minh", 420000, 750000),
          new Details("nhatrang", "Nha Trang", "TP. Hồ Chí Minh", 390000, 950000),
          new Details("dalat", "Đà Lạt", "TP. Hồ Chí Minh", 300000, 650000),
          new Details("vungtau", "Vũng Tàu", "TP. Hồ Chí Minh", 190000, 550000),
          new Details("condao", "Côn Đảo", "Côn Đảo", 180000, 1100000),
          new Details("cantho", "Cần Thơ", "TP. Hồ Chí Minh", 220000, 650000),
          new Details("phuquoc", "Phú Quốc", "Phú Quốc", 200000, 850000));

  public static void seed(Connection connection) throws SQLException {
    LocalDate firstDay = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
    for (var service : SERVICES) {
      if (!hasOffer(connection, "BUS", service.code())) addBus(connection, service, firstDay);
      if (!hasOffer(connection, "ROOM", service.code())) addRoom(connection, service, firstDay);
    }
  }

  private static boolean hasOffer(Connection c, String kind, String destination) throws SQLException {
    try (var statement = c.prepareStatement("SELECT COUNT(*) FROM offers WHERE kind=? AND destination=?")) {
      statement.setString(1, kind);
      statement.setString(2, destination);
      try (var result = statement.executeQuery()) { result.next(); return result.getInt(1) > 0; }
    }
  }

  private static void addBus(Connection c, Details d, LocalDate firstDay) throws SQLException {
    boolean island = Set.of("condao", "phuquoc").contains(d.code());
    String route = island ? "Xe đưa đón tại " + d.name() : d.departure() + " → " + d.name();
    long offer = offer(c, route + " · Ghế tiêu chuẩn", "BUS", d,
        "Một chiều · Xác nhận điểm đón sau khi đặt",
        "Dịch vụ xe một chiều đến " + d.name() + ". Giờ chạy, điểm đón và nhà vận hành cụ thể được nhân viên xác nhận theo ngày khách chọn.",
        d.busPrice(), 0, d.departure(), island ? "Xe đưa đón" : "Xe ghế ngồi / giường nằm", "Đúng tuyến",
        "Một ghế theo lịch đã chọn\nĐiều hòa và khoang hành lý\nHỗ trợ xác nhận điểm đón",
        "Một lượt xe theo hành trình\nHành lý tiêu chuẩn\nBảo hiểm hành khách",
        "Lượt về\nĐón ngoài điểm hẹn\nChi phí cá nhân");
    long resource = resource(c, "Ghế xe · " + route, "BUS", d.code(), 1, 0);
    component(c, offer, resource, "GUEST");
    stock(c, resource, firstDay, 32);
  }

  private static void addRoom(Connection c, Details d, LocalDate firstDay) throws SQLException {
    long offer = offer(c, "Phòng đôi tiêu chuẩn · " + d.name(), "ROOM", d,
        "Phòng 2 khách · Nhận 14:00, trả 12:00",
        "Phòng đôi tiêu chuẩn tại " + d.name() + ", phù hợp hai khách. Cơ sở lưu trú và địa chỉ cụ thể được xác nhận theo ngày còn phòng.",
        d.roomPrice(), 1, d.name(), "Tự túc", "Linh hoạt",
        "Phòng riêng cho 2 khách\nĐiều hòa, Wi-Fi và phòng tắm riêng\nDọn phòng hằng ngày",
        "Một đêm phòng đôi\nThuế và phí dịch vụ\nTiện nghi tiêu chuẩn", "Ăn uống và minibar\nNhận sớm hoặc trả muộn");
    long resource = resource(c, "Phòng đôi tiêu chuẩn · " + d.name(), "ROOM", d.code(), 2, d.roomPrice());
    component(c, offer, resource, "ROOM");
    stock(c, resource, firstDay, 10);
  }

  private static long offer(Connection c, String title, String kind, Details d, String subtitle,
      String description, int price, int nights, String departure, String transport, String badge,
      String highlights, String includes, String excludes) throws SQLException {
    String sql = "INSERT INTO offers(title,kind,destination,description,subtitle,image_key,price,nights,"
        + "discount_percent,active,child_percent,infant_percent,departure,transport,badge,highlights,includes,excludes) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
    try (var s = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
      int i=1; s.setString(i++,title);s.setString(i++,kind);s.setString(i++,d.code());s.setString(i++,description);
      s.setString(i++,subtitle);s.setString(i++,d.code());s.setBigDecimal(i++,BigDecimal.valueOf(price));s.setInt(i++,nights);
      s.setInt(i++,0);s.setBoolean(i++,true);s.setInt(i++,75);s.setInt(i++,0);s.setString(i++,departure);
      s.setString(i++,transport);s.setString(i++,badge);s.setString(i++,highlights);s.setString(i++,includes);s.setString(i,excludes);
      s.executeUpdate(); return key(s);
    }
  }

  private static long resource(Connection c, String name, String kind, String destination, int capacity, int nightly) throws SQLException {
    try (var s=c.prepareStatement("INSERT INTO resources(name,kind,destination,capacity_per_unit,nightly_price) VALUES(?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS)) {
      s.setString(1,name);s.setString(2,kind);s.setString(3,destination);s.setInt(4,capacity);s.setBigDecimal(5,BigDecimal.valueOf(nightly));
      s.executeUpdate();return key(s);
    }
  }

  private static void component(Connection c,long offer,long resource,String basis)throws SQLException{
    try(var s=c.prepareStatement("INSERT INTO components(offer_id,resource_id,day_offset,duration_days,basis) VALUES(?,?,0,1,?)")){
      s.setLong(1,offer);s.setLong(2,resource);s.setString(3,basis);s.executeUpdate();
    }
  }

  private static void stock(Connection c,long resource,LocalDate firstDay,int capacity)throws SQLException{
    try(var s=c.prepareStatement("INSERT INTO stocks(resource_id,service_date,capacity,reserved) VALUES(?,?,?,0)")){
      for(int day=0;day<180;day++){s.setLong(1,resource);s.setDate(2,java.sql.Date.valueOf(firstDay.plusDays(day)));s.setInt(3,capacity);s.addBatch();}
      s.executeBatch();
    }
  }

  private static long key(PreparedStatement statement)throws SQLException{
    try(var keys=statement.getGeneratedKeys()){if(!keys.next())throw new SQLException("Database did not return the inserted id");return keys.getLong(1);}
  }
}
