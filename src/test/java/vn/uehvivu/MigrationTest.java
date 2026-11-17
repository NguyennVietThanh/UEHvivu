package vn.uehvivu;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.*;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

class MigrationTest {
  @Test
  void completeCatalogHasBookableBusAndRoomAtEveryDestination() throws Exception {
    String url = "jdbc:h2:mem:catalog-" + UUID.randomUUID() + ";MODE=MSSQLServer;DB_CLOSE_DELAY=-1";
    Flyway.configure()
        .dataSource(url, "sa", "")
        .locations("classpath:db/migration/h2")
        .load()
        .migrate();
    try (var connection = DriverManager.getConnection(url, "sa", "");
        var statement = connection.createStatement()) {
      try (var result =
          statement.executeQuery(
              "SELECT kind,COUNT(*),COUNT(DISTINCT destination) FROM offers WHERE kind IN ('BUS','ROOM') GROUP BY kind ORDER BY kind")) {
        assertTrue(result.next());
        assertEquals("BUS", result.getString(1));
        assertEquals(13, result.getInt(2));
        assertEquals(13, result.getInt(3));
        assertTrue(result.next());
        assertEquals("ROOM", result.getString(1));
        assertEquals(13, result.getInt(2));
        assertEquals(13, result.getInt(3));
        assertFalse(result.next());
      }
      try (var result =
          statement.executeQuery(
              "SELECT COUNT(DISTINCT o.id) FROM offers o JOIN components c ON c.offer_id=o.id JOIN stocks s ON s.resource_id=c.resource_id WHERE o.kind IN ('BUS','ROOM')")) {
        result.next();
        assertEquals(26, result.getInt(1));
      }
      try (var result =
          statement.executeQuery(
              "SELECT COUNT(*) FROM offers o WHERE o.kind IN ('BUS','ROOM') AND NOT EXISTS (SELECT 1 FROM components c WHERE c.offer_id=o.id)")) {
        result.next();
        assertEquals(0, result.getInt(1));
      }
      try (var result =
          statement.executeQuery(
              "SELECT COUNT(*) FROM offers WHERE kind='BUS' AND (operator_name='' OR pickup_point='' OR dropoff_point='' OR departure_time='' OR arrival_time='' OR baggage_policy='')")) {
        result.next();
        assertEquals(0, result.getInt(1));
      }
      try (var result =
          statement.executeQuery(
              "SELECT COUNT(*) FROM offers WHERE TRIM(title)='' OR TRIM(subtitle)='' OR TRIM(description)='' OR price<=0 OR TRIM(departure)='' OR TRIM(transport)='' OR TRIM(highlights)='' OR TRIM(includes)='' OR TRIM(excludes)=''")) {
        result.next();
        assertEquals(0, result.getInt(1), "Mọi dịch vụ phải có đủ nội dung để hiển thị");
      }
      try (var result =
          statement.executeQuery(
              "SELECT COUNT(*) FROM offers WHERE kind='COMBO' AND LOWER(transport) LIKE '%xe%' AND (TRIM(operator_name)='' OR TRIM(pickup_point)='' OR TRIM(dropoff_point)='' OR TRIM(departure_time)='' OR TRIM(arrival_time)='' OR TRIM(baggage_policy)='')")) {
        result.next();
        assertEquals(0, result.getInt(1), "Combo có xe phải có đủ lịch vận chuyển");
      }
      try (var result =
          statement.executeQuery(
              "SELECT COUNT(*) FROM offers o WHERE o.active AND NOT EXISTS (SELECT 1 FROM components c WHERE c.offer_id=o.id)")) {
        result.next();
        assertEquals(0, result.getInt(1), "Dịch vụ mở bán phải có thành phần giữ chỗ");
      }
      try (var result =
          statement.executeQuery(
              "SELECT COUNT(*) FROM offers o WHERE o.kind IN ('TOUR','COMBO') AND (SELECT COUNT(*) FROM itinerary_days i WHERE i.offer_id=o.id) <> o.nights+1")) {
        result.next();
        assertEquals(0, result.getInt(1), "Tour và Combo phải có lịch trình đủ số ngày");
      }
      try (var result =
          statement.executeQuery(
              "SELECT COUNT(*) FROM resources r WHERE NOT EXISTS (SELECT 1 FROM stocks s WHERE s.resource_id=r.id AND s.service_date>=CURRENT_DATE)")) {
        result.next();
        assertEquals(0, result.getInt(1), "Mỗi tài nguyên phải có lịch còn chỗ trong tương lai");
      }
    }
  }

  @Test
  void upgradesLegacyBookingWithoutLosingSnapshot() throws Exception {
    String url =
        "jdbc:h2:mem:migration-" + UUID.randomUUID() + ";MODE=MSSQLServer;DB_CLOSE_DELAY=-1";
    Flyway.configure()
        .dataSource(url, "sa", "")
        .locations("classpath:db/migration/h2")
        .target("1")
        .load()
        .migrate();
    try (var connection = DriverManager.getConnection(url, "sa", "");
        var statement = connection.createStatement()) {
      statement.executeUpdate(
          "INSERT INTO accounts(email,password,full_name,role) VALUES"
              + " ('old@example.vn','hash','Khách cũ','CUSTOMER')");
      statement.executeUpdate(
          "INSERT INTO"
              + " offers(title,kind,destination,description,subtitle,image_key,price,nights,discount_percent,active)"
              + " VALUES ('Tour cũ','TOUR','dalat','Mô tả','Tour','dalat',100000,0,0,true)");
      statement.executeUpdate(
          "INSERT INTO"
              + " bookings(reference,request_key,account_id,offer_id,offer_title,start_date,guests,rooms,nights,contact_name,phone,total,status,payment_status,created_at,expires_at,policy_snapshot,price_snapshot)"
              + " VALUES ('UV-LEGACY','legacy-key',1,1,'Tour cũ','2026-12-01',2,1,2,'Khách"
              + " cũ','0901234567',200000,'CONFIRMED','SUCCEEDED',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,'Chính"
              + " sách cũ','Giá đã chốt')");
    }
    Flyway.configure()
        .dataSource(url, "sa", "")
        .locations("classpath:db/migration/h2")
        .load()
        .migrate();
    try (var connection = DriverManager.getConnection(url, "sa", "");
        var statement = connection.createStatement();
        var result =
            statement.executeQuery(
                "SELECT booking_id,title,total,price_snapshot,end_date FROM booking_items")) {
      assertTrue(result.next());
      assertEquals(1, result.getLong(1));
      assertEquals("Tour cũ", result.getString(2));
      assertEquals(200000, result.getBigDecimal(3).intValueExact());
      assertEquals("Giá đã chốt", result.getString(4));
      // V3 back-fills the check-out day from start date + nights.
      assertEquals(java.time.LocalDate.of(2026, 12, 3), result.getObject(5, java.time.LocalDate.class));
      assertFalse(result.next());
    }
  }
}
