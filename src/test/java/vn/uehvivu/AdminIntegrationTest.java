package vn.uehvivu;
import java.time.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import vn.uehvivu.service.AdminOverviewService;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@org.springframework.test.context.TestExecutionListeners(listeners=org.springframework.test.context.support.DependencyInjectionTestExecutionListener.class,mergeMode=org.springframework.test.context.TestExecutionListeners.MergeMode.REPLACE_DEFAULTS)
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class AdminIntegrationTest {
 @Autowired MockMvc mvc;
 @Autowired JdbcTemplate db;
 @Autowired AdminOverviewService overview;
 // Pages look the signed-in account up, so staff requests use the seeded admin account.
 final org.springframework.test.web.servlet.request.RequestPostProcessor admin=user("admin@uehvivu.vn").roles("ADMIN");
 /** A customer booking of the first tour, waiting for the admin to check a reported bank transfer. */
 long transferToCheck(String email){
  db.update("INSERT INTO accounts(email,password,full_name,role) VALUES(?,?,?,?)",email,"unused","Lê Minh Châu","CUSTOMER");
  long account=db.queryForObject("SELECT id FROM accounts WHERE email=?",Long.class,email);
  long offer=db.queryForObject("SELECT MIN(id) FROM offers WHERE kind='TOUR' AND active=1",Long.class);
  String reference="UV-A"+java.util.UUID.randomUUID().toString().substring(0,8);
  LocalDate start=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(20);
  db.update("INSERT INTO bookings(reference,request_key,account_id,offer_id,offer_title,start_date,guests,rooms,nights,contact_name,phone,total,status,payment_status,created_at,expires_at,policy_snapshot,price_snapshot) VALUES(?,?,?,?,?,?,2,1,2,?,?,?,?,?,?,?,?,?)",
   reference,reference,account,offer,"Tour quản trị",start,"Châu","0901112222",2000000,"PENDING_PAYMENT","AWAITING_REVIEW",LocalDateTime.now(ZoneOffset.UTC),LocalDateTime.now(ZoneOffset.UTC).plusMinutes(10),"Chính sách","Giá");
  long id=db.queryForObject("SELECT id FROM bookings WHERE reference=?",Long.class,reference);
  db.update("INSERT INTO booking_items(booking_id,offer_id,title,start_date,end_date,guests,rooms,nights,total,price_snapshot) VALUES(?,?,?,?,?,2,1,2,?,?)",id,offer,"Tour quản trị",start,start.plusDays(2),2000000,"Giá");
  return id;
 }
 @Test void dashboardListsWorkAndEveryStaffPageUsesTheAdminShell() throws Exception {
  long before=overview.todo().awaitingTransfer();
  transferToCheck("admin-dash-"+java.util.UUID.randomUUID()+"@test.vn");
  org.junit.jupiter.api.Assertions.assertEquals(before+1,overview.todo().awaitingTransfer());
  mvc.perform(get("/admin").with(admin)).andExpect(status().isOk())
   .andExpect(content().string(containsString("Việc cần làm")))
   .andExpect(content().string(containsString("href=\"/admin?payment=AWAITING_REVIEW\"")))
   .andExpect(content().string(containsString("/images/logo-light.svg")))
   .andExpect(content().string(containsString("data-open-chat")))
   // The resource and blog forms offer every destination, not only the first three.
   .andExpect(content().string(containsString("<option value=\"hagiang\">Hà Giang</option>")));
  mvc.perform(get("/admin/reviews").with(admin)).andExpect(status().isOk()).andExpect(content().string(containsString("Đánh giá của khách"))).andExpect(content().string(containsString("class=\"admin-shell\"")));
  mvc.perform(get("/admin/reviews").param("hidden","true").with(admin)).andExpect(status().isOk());
  mvc.perform(get("/admin/support").with(admin)).andExpect(status().isOk()).andExpect(content().string(containsString("class=\"admin-shell\""))).andExpect(content().string(not(containsString("Về tài khoản"))));
  mvc.perform(get("/admin/reviews").with(user("someone@test.vn"))).andExpect(status().isForbidden());
 }
 @Test void staffSeeTheWholeBookingAndKeepNotesCustomersNeverSee() throws Exception {
  String email="admin-note-"+java.util.UUID.randomUUID()+"@test.vn";
  long id=transferToCheck(email);
  mvc.perform(get("/admin/bookings/"+id).with(user(email))).andExpect(status().isForbidden());
  mvc.perform(get("/admin/bookings/"+id).with(admin)).andExpect(status().isOk())
   .andExpect(content().string(containsString(email)))
   .andExpect(content().string(containsString("Xác nhận đã nhận tiền")))
   .andExpect(content().string(containsString("Khách đã báo chuyển khoản")))
   .andExpect(content().string(not(containsString("Mô phỏng thành công"))));
  mvc.perform(post("/api/v1/admin/notes").with(admin).contentType("application/json").content("{\"bookingId\":"+id+",\"body\":\"Đã gọi khách\"}")).andExpect(status().isForbidden());
  mvc.perform(post("/api/v1/admin/notes").with(admin).with(csrf()).contentType("application/json").content("{\"bookingId\":"+id+",\"body\":\"   \"}")).andExpect(status().isBadRequest());
  mvc.perform(post("/api/v1/admin/notes").with(admin).with(csrf()).contentType("application/json").content("{\"bookingId\":999999999,\"body\":\"Không có đơn\"}")).andExpect(status().isNotFound());
  mvc.perform(post("/api/v1/admin/notes").with(user(email)).with(csrf()).contentType("application/json").content("{\"bookingId\":"+id+",\"body\":\"Khách tự ghi\"}")).andExpect(status().isForbidden());
  mvc.perform(post("/api/v1/admin/notes").with(admin).with(csrf()).contentType("application/json").content("{\"bookingId\":"+id+",\"body\":\"Đã gọi khách xác nhận giờ đón 7:00\"}")).andExpect(status().isOk());
  mvc.perform(get("/admin/bookings/"+id).with(admin)).andExpect(content().string(containsString("Đã gọi khách xác nhận giờ đón 7:00")));
  mvc.perform(get("/bookings/"+id).with(user(email))).andExpect(status().isOk()).andExpect(content().string(not(containsString("Đã gọi khách xác nhận giờ đón 7:00"))));
  mvc.perform(get("/admin/bookings/999999999").with(admin)).andExpect(status().isNotFound());
 }
 @Test void staffCatalogCanBeSearchedByNameAndKind() throws Exception {
  mvc.perform(get("/api/v1/admin/offers").param("q","hà giang").with(admin)).andExpect(status().isOk())
   .andExpect(jsonPath("$.totalItems").value(greaterThan(0))).andExpect(jsonPath("$.items[*].title",everyItem(containsStringIgnoringCase("hà giang"))));
  mvc.perform(get("/api/v1/admin/offers").param("kind","BUS").with(admin)).andExpect(jsonPath("$.items[*].kind",everyItem(is("BUS"))));
  mvc.perform(get("/api/v1/admin/offers").param("kind","SHIP").with(admin)).andExpect(status().isBadRequest());
 }
}
