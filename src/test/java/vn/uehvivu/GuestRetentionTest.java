package vn.uehvivu;
import java.time.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import vn.uehvivu.service.GuestDataRetention;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest @ActiveProfiles("test")
class GuestRetentionTest {
 @Autowired JdbcTemplate db;
 @Autowired GuestDataRetention retention;
 /** A guest order (no account) whose trip ended on the given day, with a traveler and a support request. */
 long guestOrder(LocalDate end,String status,String payment){
  String reference="UV-R"+java.util.UUID.randomUUID().toString().substring(0,8);
  long offer=db.queryForObject("SELECT MIN(id) FROM offers WHERE kind='TOUR'",Long.class);
  db.update("INSERT INTO bookings(reference,request_key,account_id,offer_id,offer_title,start_date,guests,rooms,nights,contact_name,phone,contact_email,total,status,payment_status,created_at,expires_at,policy_snapshot,price_snapshot) VALUES(?,?,NULL,?,?,?,1,1,2,?,?,?,?,?,?,?,?,?,?)",
   reference,reference,offer,"Tour lưu trữ",end.minusDays(2),"Đặng Quốc Bảo","0907654321","bao@test.vn",1500000,status,payment,LocalDateTime.now(ZoneOffset.UTC),LocalDateTime.now(ZoneOffset.UTC),"Chính sách","Giá");
  long id=db.queryForObject("SELECT id FROM bookings WHERE reference=?",Long.class,reference);
  db.update("INSERT INTO booking_items(booking_id,offer_id,title,start_date,end_date,guests,rooms,nights,total,price_snapshot) VALUES(?,?,?,?,?,1,1,2,?,?)",id,offer,"Tour lưu trữ",end.minusDays(2),end,1500000,"Giá");
  db.update("INSERT INTO booking_travelers(booking_id,full_name,age_group) VALUES(?,?,?)",id,"Đặng Quốc Bảo","ADULT");
  db.update("INSERT INTO support_requests(account_email,booking_id,subject,message,created_at) VALUES(?,?,?,?,?)","bao@test.vn",id,"Đổi giờ đón","Số nhà 12 Lê Lợi",LocalDateTime.now(ZoneOffset.UTC));
  return id;
 }
 @Test void personalDataOfOldSettledGuestOrdersIsErasedButAccountingDataStays(){
  LocalDate cutoff=LocalDate.now().minusMonths(24);
  long old=guestOrder(cutoff.minusDays(1),"COMPLETED","SUCCEEDED");
  long recent=guestOrder(cutoff.plusDays(5),"COMPLETED","SUCCEEDED");
  long refundOwed=guestOrder(cutoff.minusDays(1),"CANCELLED","REFUND_REQUESTED");
  assertTrue(retention.eraseEndedBefore(cutoff)>=1);
  var erased=db.queryForMap("SELECT contact_name,phone,contact_email,guest_access_hash,total,status FROM bookings WHERE id=?",old);
  assertEquals("Khách đã ẩn",erased.get("contact_name"));
  assertEquals("",erased.get("phone"));
  assertEquals("",erased.get("contact_email"));
  assertNull(erased.get("guest_access_hash"));
  assertEquals("COMPLETED",erased.get("status"));
  assertEquals(0,new java.math.BigDecimal("1500000").compareTo((java.math.BigDecimal)erased.get("total")));
  assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM booking_travelers WHERE booking_id=?",Integer.class,old));
  assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM support_requests WHERE booking_id=? AND (message LIKE '%Lê Lợi%' OR account_email<>'')",Integer.class,old));
  for(long kept:new long[]{recent,refundOwed}){
   assertEquals("0907654321",db.queryForObject("SELECT phone FROM bookings WHERE id=?",String.class,kept));
   assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM booking_travelers WHERE booking_id=?",Integer.class,kept));
  }
  assertEquals(0,retention.eraseEndedBefore(cutoff.minusYears(10)),"running again finds nothing new");
 }
}
