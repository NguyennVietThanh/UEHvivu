package vn.uehvivu;
import java.time.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@org.springframework.test.context.TestExecutionListeners(listeners=org.springframework.test.context.support.DependencyInjectionTestExecutionListener.class,mergeMode=org.springframework.test.context.TestExecutionListeners.MergeMode.REPLACE_DEFAULTS)
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class ReviewIntegrationTest {
 @Autowired MockMvc mvc;
 @Autowired JdbcTemplate db;
 /** A booking of one service for a new customer, starting {@code daysFromToday} days from today for {@code nights} nights. */
 long booking(String email,long offerId,String status,int daysFromToday,int nights){
  if(db.queryForObject("SELECT COUNT(*) FROM accounts WHERE email=?",Integer.class,email)==0)db.update("INSERT INTO accounts(email,password,full_name,role) VALUES(?,?,?,?)",email,"unused","Nguyễn Viết Thanh","CUSTOMER");
  long account=db.queryForObject("SELECT id FROM accounts WHERE email=?",Long.class,email);
  String reference="UV-R"+java.util.UUID.randomUUID().toString().substring(0,8);
  LocalDate start=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(daysFromToday);
  db.update("INSERT INTO bookings(reference,request_key,account_id,offer_id,offer_title,start_date,guests,rooms,nights,contact_name,phone,total,status,payment_status,created_at,expires_at,policy_snapshot,price_snapshot) VALUES(?,?,?,?,?,?,2,1,?,?,?,?,?,?,?,?,?,?)",
   reference,reference,account,offerId,"Tour đánh giá",start,nights,"Thanh","0901234567",1000000,status,"SUCCEEDED",LocalDateTime.now(),LocalDateTime.now(),"Chính sách","Giá");
  long id=db.queryForObject("SELECT id FROM bookings WHERE reference=?",Long.class,reference);
  db.update("INSERT INTO booking_items(booking_id,offer_id,title,start_date,end_date,guests,rooms,nights,total,price_snapshot) VALUES(?,?,?,?,?,2,1,?,?,?)",id,offerId,"Tour đánh giá",start,start.plusDays(nights),nights,1000000,"Giá");
  return id;
 }
 String review(long bookingId,long offerId,int rating,String body){return "{\"bookingId\":"+bookingId+",\"offerId\":"+offerId+",\"rating\":"+rating+",\"body\":\""+body+"\"}";}
 @Test void onlyCustomersWhoseTripEndedCanReviewAndStaffCanHide() throws Exception {
  long offer=db.queryForObject("SELECT MIN(id) FROM offers WHERE kind='TOUR' AND active=1",Long.class);
  String email="review-"+java.util.UUID.randomUUID()+"@test.vn";
  long done=booking(email,offer,"CONFIRMED",-5,2),upcoming=booking(email,offer,"CONFIRMED",10,2);
  // Pages look the signed-in account up, so the staff user must be the seeded admin account.
  var customer=user(email);var admin=user("admin@uehvivu.vn").roles("ADMIN");
  mvc.perform(post("/api/v1/account/reviews").with(csrf()).contentType("application/json").content(review(done,offer,5,"Rất tuyệt"))).andExpect(status().isUnauthorized());
  mvc.perform(post("/api/v1/account/reviews").with(customer).contentType("application/json").content(review(done,offer,5,"Rất tuyệt"))).andExpect(status().isForbidden());
  mvc.perform(post("/api/v1/account/reviews").with(user("other@test.vn")).with(csrf()).contentType("application/json").content(review(done,offer,5,"Không phải đơn của tôi"))).andExpect(status().isNotFound());
  mvc.perform(post("/api/v1/account/reviews").with(customer).with(csrf()).contentType("application/json").content(review(upcoming,offer,5,"Chưa đi"))).andExpect(status().isConflict());
  mvc.perform(post("/api/v1/account/reviews").with(customer).with(csrf()).contentType("application/json").content(review(done,offer,6,"Quá nhiều sao"))).andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("rating"));
  mvc.perform(post("/api/v1/account/reviews").with(customer).with(csrf()).contentType("application/json").content(review(done,offer,3,"Tạm ổn"))).andExpect(status().isOk());
  mvc.perform(post("/api/v1/account/reviews").with(customer).with(csrf()).contentType("application/json").content(review(done,offer,5,"Hướng dẫn viên nhiệt tình, lịch trình hợp lý"))).andExpect(status().isOk()).andExpect(jsonPath("$.rating").value(5));
  org.junit.jupiter.api.Assertions.assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM reviews WHERE booking_id=?",Integer.class,done));
  mvc.perform(get("/bookings/"+done).with(customer)).andExpect(status().isOk()).andExpect(content().string(containsString("Cập nhật đánh giá"))).andExpect(content().string(containsString("Hướng dẫn viên nhiệt tình")));
  mvc.perform(get("/bookings/"+upcoming).with(customer)).andExpect(status().isOk()).andExpect(content().string(containsString("sau khi chuyến đi kết thúc")));
  mvc.perform(get("/offers/"+offer)).andExpect(status().isOk())
   .andExpect(content().string(containsString("Thanh N.")))
   .andExpect(content().string(containsString("Hướng dẫn viên nhiệt tình")))
   .andExpect(content().string(not(containsString("Nguyễn Viết Thanh"))))
   .andExpect(content().string(containsString("\"aggregateRating\"")));
  String destination=db.queryForObject("SELECT destination FROM offers WHERE id=?",String.class,offer);
  mvc.perform(get("/explore").param("kind","TOUR").param("destination",destination)).andExpect(content().string(containsString("class=\"card-rating\""))).andExpect(content().string(containsString("(1 đánh giá)")));
  long reviewId=db.queryForObject("SELECT id FROM reviews WHERE booking_id=?",Long.class,done);
  mvc.perform(patch("/api/v1/admin/reviews/"+reviewId).with(customer).with(csrf()).contentType("application/json").content("{\"hidden\":true}")).andExpect(status().isForbidden());
  mvc.perform(patch("/api/v1/admin/reviews/"+reviewId).with(admin).with(csrf()).contentType("application/json").content("{\"hidden\":true}")).andExpect(status().isOk());
  mvc.perform(get("/offers/"+offer)).andExpect(content().string(not(containsString("Hướng dẫn viên nhiệt tình"))));
  mvc.perform(get("/offers/"+offer).with(admin)).andExpect(content().string(containsString("Hướng dẫn viên nhiệt tình"))).andExpect(content().string(containsString("Hiện lại đánh giá")));
  mvc.perform(patch("/api/v1/admin/reviews/999999999").with(admin).with(csrf()).contentType("application/json").content("{\"hidden\":true}")).andExpect(status().isNotFound());
 }
 @Test void searchEnginesGetRobotsSitemapAndStructuredData() throws Exception {
  long offer=db.queryForObject("SELECT MIN(id) FROM offers WHERE active=1",Long.class);
  mvc.perform(get("/robots.txt")).andExpect(status().isOk()).andExpect(content().contentTypeCompatibleWith("text/plain"))
   .andExpect(content().string(containsString("Disallow: /admin"))).andExpect(content().string(containsString("Sitemap: http://localhost/sitemap.xml")));
  mvc.perform(get("/sitemap.xml")).andExpect(status().isOk()).andExpect(content().contentTypeCompatibleWith("application/xml"))
   .andExpect(content().string(containsString("<loc>http://localhost/offers/"+offer+"</loc>")))
   .andExpect(content().string(containsString("<loc>http://localhost/explore?kind=TOUR</loc>"))).andExpect(content().string(not(containsString("/admin"))));
  mvc.perform(get("/")).andExpect(content().string(containsString("<script type=\"application/ld+json\">{\"@context\":\"https://schema.org\",\"@type\":\"Organization\"")));
  mvc.perform(get("/offers/"+offer)).andExpect(content().string(containsString("\"@type\":\"Product\""))).andExpect(content().string(containsString("\"priceCurrency\":\"VND\"")));
 }
}
