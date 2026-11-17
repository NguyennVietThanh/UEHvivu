package vn.uehvivu;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.uehvivu.domain.*;
import vn.uehvivu.service.*;
import vn.uehvivu.web.Dtos.*;

/** With mail and Turnstile keys configured: guests get booking emails, and guest booking/lookup need a robot check. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
  "spring.mail.username=dat-tour@test.vn", "spring.mail.password=app-password", "app.public-url=https://uehvivu.test/",
  "app.captcha.site-key=site-key-test", "app.captcha.secret-key=secret-key-test"})
class MailAndCaptchaTest {
  @MockitoBean JavaMailSender mail;
  @Autowired BookingService service;
  @Autowired CatalogService catalog;
  @Autowired MockMvc mvc;
  Offer offer;
  LocalDate day = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(20);

  @BeforeEach
  void setup() {
    var resource = new Resource();
    resource.name = "Tour thư";
    resource.kind = "TOUR";
    resource.destination = "dalat";
    resource.capacityPerUnit = 1;
    resource.nightlyPrice = BigDecimal.ZERO;
    catalog.resources().save(resource);
    offer = new Offer();
    offer.title = "Tour Đà Lạt có thư";
    offer.kind = "TOUR";
    offer.destination = "dalat";
    offer.description = "Test service";
    offer.subtitle = "Test";
    offer.imageKey = "dalat";
    offer.price = BigDecimal.valueOf(100000);
    catalog.offers().save(offer);
    var part = new Component();
    part.offerId = offer.id;
    part.resourceId = resource.id;
    part.basis = "GUEST";
    part.durationDays = 1;
    catalog.components().save(part);
    var stock = new Stock();
    stock.resourceId = resource.id;
    stock.serviceDate = day;
    stock.capacity = 3;
    catalog.stocks().save(stock);
  }

  SimpleMailMessage nextMail() {
    var sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
    verify(mail, timeout(5000)).send(sent.capture());
    clearInvocations(mail);
    return sent.getValue();
  }

  @Test void guestsGetAnEmailWithTheirAccessCodeAndOneForEachLaterChange() {
    var b = service.createCart(new CartInput(List.of(new Selection(offer.id, day, 1, 1, null, 0, 0)), "Lý Thu Hà", "0909111222",
        UUID.randomUUID().toString(), List.of(), "thuha@test.vn"), null);
    var booked = nextMail();
    assertArrayEquals(new String[] {"thuha@test.vn"}, booked.getTo());
    assertEquals("UEHvivu <dat-tour@test.vn>", booked.getFrom());
    assertTrue(booked.getSubject().contains(b.reference));
    assertTrue(booked.getText().contains("Mã truy cập: " + b.guestAccessCode), booked.getText());
    assertTrue(booked.getText().contains("https://uehvivu.test/booking-lookup"), booked.getText());

    service.pay(b.id, "admin@uehvivu.vn", new PaymentInput("SUCCESS", "mail-" + UUID.randomUUID()), true);
    var paid = nextMail();
    assertTrue(paid.getSubject().contains("đã xác nhận thanh toán"));
    assertFalse(paid.getText().contains("Mã truy cập"), "the access code is only sent once");

    service.cancelGuest(b.id);
    assertTrue(nextMail().getText().contains("sẽ được hoàn lại"));
    service.refund(b.id, "admin@uehvivu.vn");
    assertTrue(nextMail().getSubject().contains("đã hoàn tiền"));
  }

  @Test void guestBookingAndLookupNeedTheRobotCheckButSignedInCustomersDoNot() throws Exception {
    String guest = "{\"offerId\":" + offer.id + ",\"date\":\"" + day + "\",\"guests\":1,\"rooms\":1,\"contactName\":\"Khách\",\"phone\":\"0909111222\","
        + "\"email\":\"khach@test.vn\",\"requestKey\":\"" + UUID.randomUUID() + "\",\"children\":0,\"infants\":0,\"travelers\":[]}";
    mvc.perform(post("/api/v1/bookings").with(csrf()).contentType("application/json").content(guest))
        .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("không phải robot")));
    mvc.perform(get("/offers/" + offer.id)).andExpect(content().string(org.hamcrest.Matchers.containsString("data-sitekey=\"site-key-test\"")));
    mvc.perform(post("/booking-lookup").with(csrf()).param("reference", "UV-0123456789ABCDEF").param("phone", "0909111222"))
        .andExpect(content().string(org.hamcrest.Matchers.containsString("không phải robot")));
    var customer = new Account();
    customer.email = UUID.randomUUID() + "@test.vn";
    customer.fullName = "Khách có tài khoản";
    customer.password = "unused";
    customer.role = "CUSTOMER";
    service.accounts().save(customer);
    mvc.perform(post("/api/v1/bookings").with(user(customer.email)).with(csrf()).contentType("application/json")
            .content(guest.replace("\"email\":\"khach@test.vn\",", "")))
        .andExpect(status().isCreated());
    mvc.perform(get("/offers/" + offer.id).with(user(customer.email)))
        .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("cf-turnstile"))));
  }
}
