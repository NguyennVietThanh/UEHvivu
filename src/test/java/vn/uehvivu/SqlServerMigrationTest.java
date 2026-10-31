package vn.uehvivu;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import java.sql.*;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** Upgrades a populated V1 database on real SQL Server and re-runs the sample seed script. */
@Tag("sqlserver")
class SqlServerMigrationTest {
  static final String DATABASE = "UEHvivu_migration_test";
  static final String SERVER =
      "jdbc:sqlserver://"
          + System.getenv().getOrDefault("IT_SQLSERVER", "localhost:1433")
          + ";integratedSecurity=true;encrypt=true;trustServerCertificate=true;databaseName=";

  static void onMaster(String sql) throws SQLException {
    try (var connection = DriverManager.getConnection(SERVER + "master");
        var statement = connection.createStatement()) {
      statement.execute(sql);
    }
  }

  static void dropDatabase() throws SQLException {
    onMaster(
        "IF DB_ID(N'"
            + DATABASE
            + "') IS NOT NULL BEGIN ALTER DATABASE ["
            + DATABASE
            + "] SET SINGLE_USER WITH ROLLBACK IMMEDIATE; DROP DATABASE ["
            + DATABASE
            + "]; END");
  }

  static Flyway flyway(String target) {
    var config =
        Flyway.configure()
            .dataSource(new DriverManagerDataSource(SERVER + DATABASE))
            .locations("classpath:db/migration/sqlserver");
    return (target == null ? config : config.target(target)).load();
  }

  /** Executes a T-SQL batch and drains every result so errors raised late in it surface. */
  static void executeBatch(Statement statement, String sql) throws SQLException {
    boolean isResult = statement.execute(sql);
    while (true) {
      if (isResult) {
        try (var result = statement.getResultSet()) {
          while (result.next()) {}
        }
      } else if (statement.getUpdateCount() == -1) break;
      isResult = statement.getMoreResults();
    }
  }

  static long count(Statement statement, String sql) throws SQLException {
    try (var result = statement.executeQuery(sql)) {
      result.next();
      return result.getLong(1);
    }
  }

  @Test
  void upgradesPopulatedDatabaseAndSeedScriptIsRepeatable() throws Exception {
    dropDatabase();
    onMaster("CREATE DATABASE [" + DATABASE + "]");
    try {
      flyway("1").migrate();
      try (var connection = DriverManager.getConnection(SERVER + DATABASE);
          var statement = connection.createStatement()) {
        statement.executeUpdate(
            "INSERT INTO accounts(email,password,full_name,role) VALUES"
                + " (N'old@example.vn',N'hash',N'Khách cũ',N'CUSTOMER')");
        statement.executeUpdate(
            "INSERT INTO"
                + " offers(title,kind,destination,description,subtitle,image_key,price,nights,discount_percent,active)"
                + " VALUES (N'Tour cũ',N'TOUR',N'dalat',N'Mô tả',N'Tour',N'dalat',100000,0,0,1)");
        statement.executeUpdate(
            "INSERT INTO"
                + " bookings(reference,request_key,account_id,offer_id,offer_title,start_date,guests,rooms,nights,contact_name,phone,total,status,payment_status,created_at,expires_at,policy_snapshot,price_snapshot)"
                + " VALUES (N'UV-LEGACY',N'legacy-key',1,1,N'Tour cũ','2026-12-01',2,1,2,N'Khách"
                + " cũ',N'0901234567',200000,N'CONFIRMED',N'SUCCEEDED',SYSUTCDATETIME(),SYSUTCDATETIME(),N'Chính"
                + " sách cũ',N'Giá đã chốt')");
      }
      flyway(null).migrate();
      try (var connection = DriverManager.getConnection(SERVER + DATABASE);
          var statement = connection.createStatement()) {
        try (var result =
            statement.executeQuery(
                "SELECT booking_id,title,total,price_snapshot,end_date FROM booking_items")) {
          assertTrue(result.next());
          assertEquals(1, result.getLong(1));
          assertEquals("Tour cũ", result.getString(2));
          assertEquals(200000, result.getBigDecimal(3).intValueExact());
          assertEquals("Giá đã chốt", result.getString(4));
          assertEquals(
              java.time.LocalDate.of(2026, 12, 3), result.getObject(5, java.time.LocalDate.class));
          assertFalse(result.next());
        }

        String script = Files.readString(Path.of("database/seed-10-per-table.sql"));
        String use = "USE [UEHvivu];";
        // The script targets the live database; run it against this test database instead.
        assertTrue(script.startsWith(use), "seed script must start with " + use);
        script = script.substring(use.length());
        executeBatch(statement, script);
        executeBatch(statement, script);

        assertEquals(
            10, count(statement, "SELECT COUNT(*) FROM bookings WHERE request_key LIKE N'sample-v1-%'"));
        assertEquals(
            10, count(statement, "SELECT COUNT(*) FROM accounts WHERE email LIKE N'sample%@example.invalid'"));
        assertEquals(10, count(statement, "SELECT COUNT(*) FROM offers WHERE title LIKE N'[[]Mẫu %'"));
        assertEquals(
            0,
            count(
                statement,
                "SELECT COUNT(*) FROM stocks s WHERE s.reserved <> (SELECT COALESCE(SUM(a.quantity),0)"
                    + " FROM allocations a WHERE a.stock_id=s.id AND a.released=0)"));
        assertEquals(
            0,
            count(
                statement,
                "SELECT COUNT(*) FROM bookings b WHERE b.total <> (SELECT COALESCE(SUM(i.total),0)"
                    + " FROM booking_items i WHERE i.booking_id=b.id)"));
        assertEquals(
            0,
            count(
                statement,
                "SELECT COUNT(*) FROM booking_items WHERE end_date <> DATEADD(DAY, nights, start_date)"));
      }
    } finally {
      dropDatabase();
    }
  }
}
