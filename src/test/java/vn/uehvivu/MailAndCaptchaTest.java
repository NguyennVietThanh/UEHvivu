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

  @Autowired org.springframework.jdbc.core.JdbcTemplate db;

  org.springframework.test.web.servlet.RequestBuilder login(String email, String password) {
    return org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin("/login").user(email).password(password);
  }

  String register(String email) throws Exception {
    mvc.perform(post("/register").with(csrf()).param("fullName", "Vũ Minh Khoa").param("email", email)
            .param("password", "MatKhauMoi2026").param("confirmPassword", "MatKhauMoi2026"))
        .andExpect(redirectedUrl("/login?checkEmail"));
    var sent = nextMail();
    assertArrayEquals(new String[] {email}, sent.getTo());
    var link = java.util.regex.Pattern.compile("https://uehvivu\\.test/verify-email\\?token=([A-Za-z0-9_-]{43})").matcher(sent.getText());
    assertTrue(link.find(), sent.getText());
    return link.group(1);
  }

  @Test void newSignUpsConfirmTheirEmailBeforeSigningIn() throws Exception {
    String email = "dangky-" + UUID.randomUUID() + "@test.vn", token = register(email);
    assertEquals(Boolean.FALSE, db.queryForObject("SELECT email_verified FROM accounts WHERE email=?", Boolean.class, email));
    assertNotEquals(token, db.queryForObject("SELECT verify_token_hash FROM accounts WHERE email=?", String.class, email), "only a hash is stored");
    mvc.perform(login(email, "MatKhauMoi2026")).andExpect(redirectedUrl("/login?unverified"));
    // A wrong password says nothing about the account being unconfirmed.
    mvc.perform(login(email, "sai-mat-khau-1")).andExpect(redirectedUrl("/login?error"));
    mvc.perform(get("/verify-email").param("token", "khong-dung")).andExpect(redirectedUrl("/login?verifyFailed"));
    mvc.perform(get("/verify-email").param("token", token)).andExpect(redirectedUrl("/login?verified"));
    mvc.perform(login(email, "MatKhauMoi2026"))
        .andExpect(org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated());
    mvc.perform(get("/verify-email").param("token", token)).andExpect(redirectedUrl("/login?verifyFailed"));
  }

  @Test void confirmationLinksExpireAndCanBeResentOnceAMinute() throws Exception {
    String email = "guilai-" + UUID.randomUUID() + "@test.vn", first = register(email);
    db.update("UPDATE accounts SET verify_sent_at=? WHERE email=?", LocalDateTime.now(ZoneOffset.UTC).minusHours(25), email);
    mvc.perform(get("/verify-email").param("token", first)).andExpect(redirectedUrl("/login?verifyFailed"));
    mvc.perform(post("/verify-email/resend").with(csrf()).param("email", email.toUpperCase())).andExpect(redirectedUrl("/login?resent"));
    String second = nextMail().getText().replaceAll("(?s).*token=([A-Za-z0-9_-]{43}).*", "$1");
    // Asking again within the minute, or for an unknown email, sends nothing and answers the same way.
    mvc.perform(post("/verify-email/resend").with(csrf()).param("email", email)).andExpect(redirectedUrl("/login?resent"));
    mvc.perform(post("/verify-email/resend").with(csrf()).param("email", "khong-ton-tai@test.vn")).andExpect(redirectedUrl("/login?resent"));
    verify(mail, after(500).never()).send(any(SimpleMailMessage.class));
    mvc.perform(get("/verify-email").param("token", second)).andExpect(redirectedUrl("/login?verified"));
  }

  @Autowired org.springframework.security.crypto.password.PasswordEncoder encoder;

  @Test void forgottenPasswordsAreResetByAOneHourSingleUseLink() throws Exception {
    String email = "quenmk-" + UUID.randomUUID() + "@test.vn";
    db.update("INSERT INTO accounts(email,password,full_name,role) VALUES(?,?,?,?)", email, encoder.encode("MatKhauCu2026"), "Hồ Thị Lan", "CUSTOMER");
    mvc.perform(post("/forgot-password").with(csrf()).param("email", " " + email.toUpperCase() + " ")).andExpect(redirectedUrl("/forgot-password?sent"));
    var sent = nextMail();
    assertArrayEquals(new String[] {email}, sent.getTo());
    var link = java.util.regex.Pattern.compile("https://uehvivu\\.test/reset-password\\?token=([A-Za-z0-9_-]{43})").matcher(sent.getText());
    assertTrue(link.find(), sent.getText());
    String token = link.group(1);
    // Asking again within the minute, or for an unknown email, sends nothing and looks the same.
    mvc.perform(post("/forgot-password").with(csrf()).param("email", email)).andExpect(redirectedUrl("/forgot-password?sent"));
    mvc.perform(post("/forgot-password").with(csrf()).param("email", "khong-co@test.vn")).andExpect(redirectedUrl("/forgot-password?sent"));
    verify(mail, after(500).never()).send(any(SimpleMailMessage.class));

    mvc.perform(get("/reset-password").param("token", token)).andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"confirmPassword\"")));
    mvc.perform(post("/reset-password").with(csrf()).param("token", token).param("password", "MatKhauMoi2026").param("confirmPassword", "KhacNhau2026"))
        .andExpect(redirectedUrl("/reset-password?token=" + token)).andExpect(flash().attribute("error", "Hai lần nhập mật khẩu không khớp."));
    mvc.perform(post("/reset-password").with(csrf()).param("token", token).param("password", "MatKhauMoi2026").param("confirmPassword", "MatKhauMoi2026"))
        .andExpect(redirectedUrl("/login?passwordReset"));
    mvc.perform(login(email, "MatKhauCu2026")).andExpect(redirectedUrl("/login?error"));
    mvc.perform(login(email, "MatKhauMoi2026"))
        .andExpect(org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated());
    mvc.perform(get("/reset-password").param("token", token)).andExpect(content().string(org.hamcrest.Matchers.containsString("đã hết hạn")));

    // A link older than an hour no longer works.
    db.update("UPDATE accounts SET reset_sent_at=? WHERE email=?", LocalDateTime.now(ZoneOffset.UTC).minusMinutes(2), email);
    mvc.perform(post("/forgot-password").with(csrf()).param("email", email));
    String late = nextMail().getText().replaceAll("(?s).*token=([A-Za-z0-9_-]{43}).*", "$1");
    db.update("UPDATE accounts SET reset_sent_at=? WHERE email=?", LocalDateTime.now(ZoneOffset.UTC).minusMinutes(61), email);
    mvc.perform(post("/reset-password").with(csrf()).param("token", late).param("password", "MatKhauKhac2026").param("confirmPassword", "MatKhauKhac2026"))
        .andExpect(flash().attribute("error", org.hamcrest.Matchers.containsString("hết hạn")));
  }
}
