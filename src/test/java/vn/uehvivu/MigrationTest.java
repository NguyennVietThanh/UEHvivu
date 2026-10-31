package vn.uehvivu;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.*;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

class MigrationTest {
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
