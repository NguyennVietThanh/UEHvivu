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
 @Autowired org.springframework.security.crypto.password.PasswordEncoder encoder;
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
 @Test void staffFindCustomersAndLockingStopsSignIn() throws Exception {
  String email="khach-khoa-"+java.util.UUID.randomUUID()+"@test.vn",password="MatKhau!2026";
  db.update("INSERT INTO accounts(email,password,full_name,role,phone) VALUES(?,?,?,?,?)",email,encoder.encode(password),"Phan Thị Diệu","CUSTOMER","0909123456");
  long id=db.queryForObject("SELECT id FROM accounts WHERE email=?",Long.class,email),adminId=db.queryForObject("SELECT id FROM accounts WHERE email='admin@uehvivu.vn'",Long.class);
  var login=org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin("/login").user(email).password(password);
  mvc.perform(login).andExpect(org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated());
  mvc.perform(get("/admin/customers").param("q","diệu").with(admin)).andExpect(status().isOk()).andExpect(content().string(containsString(email)));
  mvc.perform(get("/admin/customers").param("q","0909123456").with(admin)).andExpect(content().string(containsString("Phan Thị Diệu")));
  // LIKE wildcards in the query are matched literally.
  mvc.perform(get("/admin/customers").param("q","100%_x").with(admin)).andExpect(status().isOk()).andExpect(content().string(containsString("Không tìm thấy khách phù hợp")));
  mvc.perform(get("/admin/customers/"+id).with(admin)).andExpect(status().isOk()).andExpect(content().string(containsString("Khóa tài khoản")));
  mvc.perform(get("/admin/customers/"+adminId).with(admin)).andExpect(status().isNotFound());
  String lock="{\"locked\":true}",unlock="{\"locked\":false}";
  mvc.perform(patch("/api/v1/admin/customers/"+id).with(user(email)).with(csrf()).contentType("application/json").content(lock)).andExpect(status().isForbidden());
  mvc.perform(patch("/api/v1/admin/customers/"+adminId).with(admin).with(csrf()).contentType("application/json").content(lock)).andExpect(status().isConflict());
  mvc.perform(patch("/api/v1/admin/customers/"+id).with(admin).with(csrf()).contentType("application/json").content(lock)).andExpect(status().isOk());
  mvc.perform(login).andExpect(org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated()).andExpect(redirectedUrl("/login?disabled"));
  // A wrong password must not reveal that the account exists and is locked.
  mvc.perform(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin("/login").user(email).password("sai-mat-khau")).andExpect(redirectedUrl("/login?error"));
  mvc.perform(get("/admin/customers/"+id).with(admin)).andExpect(content().string(containsString("Mở khóa tài khoản")));
  mvc.perform(patch("/api/v1/admin/customers/"+id).with(admin).with(csrf()).contentType("application/json").content(unlock)).andExpect(status().isOk());
  mvc.perform(login).andExpect(org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated());
 }
 @Test void ordersExportAsExcelSafeUtf8Csv() throws Exception {
  String email="admin-csv-"+java.util.UUID.randomUUID()+"@test.vn";
  long id=transferToCheck(email);
  db.update("UPDATE bookings SET contact_name=? WHERE id=?","=HYPERLINK(\"http://x\")",id);
  String reference=db.queryForObject("SELECT reference FROM bookings WHERE id=?",String.class,id);
  var response=mvc.perform(get("/admin/exports/bookings.csv").param("q",reference).with(admin)).andExpect(status().isOk())
   .andExpect(header().string("Content-Disposition",startsWith("attachment; filename=\"don-hang-"))).andReturn().getResponse();
  org.junit.jupiter.api.Assertions.assertTrue(response.getContentType().startsWith("text/csv"));
  String body=response.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
  org.junit.jupiter.api.Assertions.assertTrue(body.startsWith("\uFEFF\"Mã đơn\""),"UTF-8 BOM then the header");
  org.junit.jupiter.api.Assertions.assertTrue(body.contains("\"'=HYPERLINK(\"\"http://x\"\")\""),"formula cells are kept as text");
  org.junit.jupiter.api.Assertions.assertTrue(body.contains("\"2000000\""),"amount without separators");
  org.junit.jupiter.api.Assertions.assertEquals(2,body.split("\r\n").length,"header and one order");
  mvc.perform(get("/admin/exports/bookings.csv").param("status","BOGUS").with(admin)).andExpect(status().isBadRequest());
  mvc.perform(get("/admin/exports/bookings.csv").with(user(email))).andExpect(status().isForbidden());
 }
 @Test void staffCatalogCanBeSearchedByNameAndKind() throws Exception {
  mvc.perform(get("/api/v1/admin/offers").param("q","hà giang").with(admin)).andExpect(status().isOk())
   .andExpect(jsonPath("$.totalItems").value(greaterThan(0))).andExpect(jsonPath("$.items[*].title",everyItem(containsStringIgnoringCase("hà giang"))));
  mvc.perform(get("/api/v1/admin/offers").param("kind","BUS").with(admin)).andExpect(jsonPath("$.items[*].kind",everyItem(is("BUS"))));
  mvc.perform(get("/api/v1/admin/offers").param("kind","SHIP").with(admin)).andExpect(status().isBadRequest());
 }
 /** Creates a staff account through the admin API and returns its one-time password. */
 String addStaff(String email,String role) throws Exception {
  String body=mvc.perform(post("/api/v1/admin/staff").with(admin).with(csrf()).contentType("application/json")
    .content("{\"fullName\":\"Ngô Thảo Vy\",\"email\":\""+email+"\",\"role\":\""+role+"\"}"))
   .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
  return body.replaceAll(".*\"password\":\"([^\"]+)\".*","$1");
 }
 @Test void customerCareStaffSeeOrdersButCannotTouchMoneyCatalogOrAccounts() throws Exception {
  String email="cskh-"+java.util.UUID.randomUUID()+"@test.vn",password=addStaff(email,"STAFF");
  mvc.perform(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin("/login").user(email).password(password))
   .andExpect(org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated().withRoles("STAFF"));
  var staff=user(email).roles("STAFF");
  long id=transferToCheck("cskh-khach-"+java.util.UUID.randomUUID()+"@test.vn");
  // What customer care needs.
  mvc.perform(get("/admin").with(staff)).andExpect(status().isOk()).andExpect(content().string(containsString("Nhân viên CSKH")))
   .andExpect(content().string(not(containsString("id=\"admin-offers\"")))).andExpect(content().string(not(containsString("order-export"))))
   .andExpect(content().string(not(containsString("/admin/staff"))));
  mvc.perform(get("/admin/bookings/"+id).with(staff)).andExpect(status().isOk()).andExpect(content().string(not(containsString("data-order-action"))));
  mvc.perform(get("/api/v1/admin/bookings").with(staff)).andExpect(status().isOk());
  mvc.perform(get("/admin/customers").with(staff)).andExpect(status().isOk());
  mvc.perform(get("/admin/support").with(staff)).andExpect(status().isOk());
  mvc.perform(post("/api/v1/admin/notes").with(staff).with(csrf()).contentType("application/json").content("{\"bookingId\":"+id+",\"body\":\"Đã gọi khách\"}")).andExpect(status().isOk());
  // What only administrators may do; the server refuses it, not just the page.
  mvc.perform(get("/api/v1/admin/offers").with(staff)).andExpect(status().isForbidden());
  mvc.perform(put("/api/v1/admin/stock-ranges").with(staff).with(csrf()).contentType("application/json").content("{}")).andExpect(status().isForbidden());
  mvc.perform(post("/api/v1/admin/bookings/"+id+"/manual-payments").with(staff).with(csrf()).contentType("application/json")
    .content("{\"outcome\":\"SUCCESS\",\"eventKey\":\"staff-try-0000000001\"}")).andExpect(status().isForbidden());
  mvc.perform(get("/admin/exports/bookings.csv").with(staff)).andExpect(status().isForbidden());
  mvc.perform(get("/admin/staff").with(staff)).andExpect(status().isForbidden());
  mvc.perform(get("/admin/activity").with(staff)).andExpect(status().isForbidden());
  mvc.perform(delete("/api/v1/admin/chat/messages").param("email","x@test.vn").with(staff).with(csrf())).andExpect(status().isForbidden());
  mvc.perform(patch("/api/v1/admin/customers/1").with(staff).with(csrf()).contentType("application/json").content("{\"locked\":true}")).andExpect(status().isForbidden());
  // Cancelling goes through the customer API, where staff are not owners.
  mvc.perform(post("/api/v1/bookings/"+id+"/cancellations").with(staff).with(csrf())).andExpect(status().isNotFound());
  org.junit.jupiter.api.Assertions.assertEquals("PENDING_PAYMENT",db.queryForObject("SELECT status FROM bookings WHERE id=?",String.class,id));
 }
 @Test void staffAccountsAreManagedAndEveryChangeIsLogged() throws Exception {
  String email="nv-"+java.util.UUID.randomUUID()+"@test.vn",first=addStaff(email,"STAFF");
  long staffId=db.queryForObject("SELECT id FROM accounts WHERE email=?",Long.class,email),adminId=db.queryForObject("SELECT id FROM accounts WHERE email='admin@uehvivu.vn'",Long.class);
  mvc.perform(post("/api/v1/admin/staff").with(admin).with(csrf()).contentType("application/json")
    .content("{\"fullName\":\"Trùng\",\"email\":\""+email.toUpperCase()+"\",\"role\":\"STAFF\"}")).andExpect(status().isConflict());
  mvc.perform(post("/api/v1/admin/staff").with(admin).with(csrf()).contentType("application/json")
    .content("{\"fullName\":\"Sai vai trò\",\"email\":\"x-"+email+"\",\"role\":\"CUSTOMER\"}")).andExpect(status().isBadRequest());
  mvc.perform(patch("/api/v1/admin/staff/"+adminId).with(admin).with(csrf()).contentType("application/json").content("{\"locked\":true}")).andExpect(status().isConflict());
  String second=mvc.perform(post("/api/v1/admin/staff/"+staffId+"/password-resets").with(admin).with(csrf())).andExpect(status().isOk())
   .andReturn().getResponse().getContentAsString().replaceAll(".*\"password\":\"([^\"]+)\".*","$1");
  var login=(java.util.function.Function<String,org.springframework.test.web.servlet.RequestBuilder>)pw->org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin("/login").user(email).password(pw);
  mvc.perform(login.apply(first)).andExpect(redirectedUrl("/login?error"));
  mvc.perform(login.apply(second)).andExpect(org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated());
  mvc.perform(patch("/api/v1/admin/staff/"+staffId).with(admin).with(csrf()).contentType("application/json").content("{\"locked\":true}")).andExpect(status().isOk());
  mvc.perform(login.apply(second)).andExpect(redirectedUrl("/login?disabled"));
  mvc.perform(get("/admin/staff").with(admin)).andExpect(status().isOk()).andExpect(content().string(containsString(email)));
  // Money and schedule changes land in the log with who did them.
  long booking=transferToCheck("log-khach-"+java.util.UUID.randomUUID()+"@test.vn");
  String reference=db.queryForObject("SELECT reference FROM bookings WHERE id=?",String.class,booking);
  mvc.perform(post("/api/v1/admin/bookings/"+booking+"/manual-payments").with(admin).with(csrf()).contentType("application/json")
    .content("{\"outcome\":\"SUCCESS\",\"eventKey\":\"log-"+java.util.UUID.randomUUID()+"\"}")).andExpect(status().isOk());
  long resource=db.queryForObject("SELECT MIN(id) FROM resources",Long.class);
  LocalDate from=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(200);
  mvc.perform(put("/api/v1/admin/stock-ranges").with(admin).with(csrf()).contentType("application/json")
    .content("{\"resourceId\":"+resource+",\"from\":\""+from+"\",\"to\":\""+from.plusDays(1)+"\",\"capacity\":12}")).andExpect(status().isOk());
  mvc.perform(get("/admin/exports/bookings.csv").param("q",reference).with(admin)).andExpect(status().isOk());
  // Other tests write to the same log, so read this test's entries from the table and check the page shows the newest.
  String log=String.join("\n",db.queryForList("SELECT CONCAT(area,': ',summary) FROM admin_actions WHERE actor_email='admin@uehvivu.vn' AND (summary LIKE ? OR summary LIKE ?) ORDER BY id",
    String.class,"%"+email+"%","%"+reference+"%"))+"\n"+db.queryForObject("SELECT summary FROM admin_actions WHERE area='SCHEDULE' ORDER BY id DESC FETCH FIRST 1 ROWS ONLY",String.class);
  for(String expected:new String[]{"STAFF: Thêm tài khoản Nhân viên CSKH","STAFF: Đặt lại mật khẩu cho Nhân viên CSKH","STAFF: Khóa tài khoản Nhân viên CSKH",
    "PAYMENT: Xác nhận đã nhận 2.000.000 ₫ cho đơn "+reference,"EXPORT: Xuất CSV 1 đơn hàng · tìm \""+reference+"\"","Mở lịch 12 chỗ/ngày"})
   org.junit.jupiter.api.Assertions.assertTrue(log.contains(expected),expected+" missing from:\n"+log);
  mvc.perform(get("/admin/activity").with(admin)).andExpect(status().isOk()).andExpect(content().string(containsString("Xuất CSV 1 đơn hàng")));
  mvc.perform(get("/admin/activity").param("area","EXPORT").with(admin)).andExpect(content().string(not(containsString("Mở lịch"))));
 }
}
