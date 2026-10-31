package vn.uehvivu;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.IntFunction;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.ActiveProfiles;
import vn.uehvivu.config.ExpiryJob;
import vn.uehvivu.domain.*;
import vn.uehvivu.service.*;
import vn.uehvivu.web.Dtos.*;

/**
 * Runs every BookingIntegrationTest case plus race scenarios against a real SQL Server database
 * (UEHvivu_test). Excluded from the normal build; run with test-sqlserver.ps1.
 */
@Tag("sqlserver")
@ActiveProfiles(value = "sqlserver-it", inheritProfiles = false)
class SqlServerBookingIntegrationTest extends BookingIntegrationTest {
  @Autowired ExpiryJob expiryJob;

  @TestConfiguration
  static class CleanTestDatabase {
    @Bean
    FlywayMigrationStrategy cleanThenMigrate() {
      return flyway -> {
        try (var connection = flyway.getConfiguration().getDataSource().getConnection();
            var result = connection.createStatement().executeQuery("SELECT DB_NAME()")) {
          result.next();
          // Never wipe a database that is not a dedicated test database.
          if (!result.getString(1).endsWith("_test"))
            throw new IllegalStateException("Refusing to clean database " + result.getString(1));
        } catch (java.sql.SQLException e) {
          throw new IllegalStateException(e);
        }
        flyway.clean();
        flyway.migrate();
      };
    }
  }

  Account account(String name) {
    Account a = new Account();
    a.email = UUID.randomUUID() + "@test.vn";
    a.fullName = name;
    a.password = "unused";
    a.role = "CUSTOMER";
    return service.accounts().save(a);
  }

  Offer offerSharingResource() {
    Offer other = new Offer();
    other.title = "Shared";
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
    return other;
  }

  int reserved(Long stockId) {
    return catalog.stocks().findById(stockId).orElseThrow().reserved;
  }

  int activeAllocations(Long stockId) {
    return service.allocations().findAll().stream()
        .filter(a -> a.stockId.equals(stockId) && !a.released)
        .mapToInt(a -> a.quantity)
        .sum();
  }

  /** Starts all tasks at once; a task may only fail with a 409 Problem. Returns successes. */
  int race(int tasks, IntFunction<Object> task) throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(tasks);
    CountDownLatch start = new CountDownLatch(1);
    try {
      var futures = new ArrayList<Future<Boolean>>();
      for (int i = 0; i < tasks; i++) {
        int index = i;
        futures.add(
            pool.submit(
                () -> {
                  start.await();
                  try {
                    task.apply(index);
                    return true;
                  } catch (Problem e) {
                    assertEquals(409, e.status, e.getMessage());
                    return false;
                  }
                }));
      }
      start.countDown();
      int success = 0;
      for (var future : futures) if (future.get(60, TimeUnit.SECONDS)) success++;
      return success;
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  void tenCustomersRacingForThreeSeatsNeverOversell() throws Exception {
    Offer other = offerSharingResource();
    var buyers = new ArrayList<Account>();
    for (int i = 0; i < 10; i++) buyers.add(account("Khách " + i));
    int success =
        race(
            buyers.size(),
            i ->
                service.create(
                    input(i % 2 == 0 ? offer.id : other.id, 1, UUID.randomUUID().toString()),
                    buyers.get(i).email));
    assertEquals(3, success);
    assertEquals(3, reserved(stock.id));
    assertEquals(3, activeAllocations(stock.id));
  }

  @Test
  void latePaymentRacingExpiryNeverConfirmsAndReleasesOnce() throws Exception {
    for (int round = 0; round < 10; round++) {
      var b = create(1);
      b.expiresAt = service.now().minusSeconds(1);
      service.bookings().save(b);
      race(
          2,
          i ->
              i == 0
                  ? service.pay(
                      b.id,
                      customer.email,
                      new PaymentInput("SUCCESS", UUID.randomUUID().toString()),
                      false)
                  : service.expire(b.id));
      assertEquals("EXPIRED", service.bookings().findById(b.id).orElseThrow().status);
      assertTrue(service.payments().findByBookingIdOrderByIdAsc(b.id).isEmpty());
      assertEquals(0, reserved(stock.id));
      assertEquals(0, activeAllocations(stock.id));
    }
  }

  @Test
  void paymentBeforeDeadlineWinsOverExpiryJob() throws Exception {
    for (int round = 0; round < 5; round++) {
      var b = create(1);
      race(
          2,
          i -> {
            if (i == 0)
              return service.pay(
                  b.id,
                  customer.email,
                  new PaymentInput("SUCCESS", UUID.randomUUID().toString()),
                  false);
            expiryJob.run();
            return null;
          });
      assertEquals("CONFIRMED", service.bookings().findById(b.id).orElseThrow().status);
      assertEquals(1, reserved(stock.id));
      service.cancel(b.id, customer.email);
      assertEquals(0, reserved(stock.id));
    }
  }

  @Test
  void cancellationRacingPaymentKeepsInventoryConsistent() throws Exception {
    for (int round = 0; round < 5; round++) {
      var b = create(1);
      race(
          2,
          i ->
              i == 0
                  ? service.pay(
                      b.id,
                      customer.email,
                      new PaymentInput("SUCCESS", UUID.randomUUID().toString()),
                      false)
                  : service.cancel(b.id, customer.email));
      var after = service.bookings().findById(b.id).orElseThrow();
      boolean paid =
          service.payments().findByBookingIdOrderByIdAsc(b.id).stream()
              .anyMatch(p -> p.status.equals("SUCCEEDED"));
      assertEquals("CANCELLED", after.status);
      assertEquals(paid ? "REFUND_REQUESTED" : "PENDING", after.paymentStatus);
      assertEquals(0, reserved(stock.id));
      assertEquals(0, activeAllocations(stock.id));
    }
  }

  @Test
  void cartLinesSharingOneResourceReserveTheirSum() {
    var combo = catalog.search("COMBO", "dalat", null).getFirst();
    var tour = catalog.search("TOUR", "dalat", "khám phá").getFirst();
    Long tourResource = catalog.components().findByOfferIdOrderByIdAsc(tour.id).getFirst().resourceId;
    var tourStock = catalog.stocks().findByResourceIdAndServiceDate(tourResource, day).orElseThrow();
    int before = tourStock.reserved;
    var b =
        service.createCart(
            new CartInput(
                List.of(new Selection(combo.id, day, 2, 1), new Selection(tour.id, day, 3, 1)),
                "Khách giỏ",
                "0901234567",
                UUID.randomUUID().toString(),
                adults(3)),
            customer.email);
    assertEquals(before + 5, reserved(tourStock.id));
    assertEquals(
        0,
        b.total.compareTo(
            service.items(b.id).stream().map(i -> i.total).reduce(BigDecimal.ZERO, BigDecimal::add)));
    service.cancel(b.id, customer.email);
    assertEquals(before, reserved(tourStock.id));
  }
}
