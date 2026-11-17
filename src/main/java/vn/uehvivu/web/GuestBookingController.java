package vn.uehvivu.web;

import jakarta.servlet.http.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import vn.uehvivu.domain.Booking;
import vn.uehvivu.service.*;

@Controller
public class GuestBookingController {
  private final BookingService booking;
  private final GuestBookingAccess access;
  private final Captcha captcha;
  private final org.springframework.jdbc.core.JdbcTemplate db;
  @Value("${app.hold-minutes}") int holdMinutes;
  @Value("${app.demo-payments}") boolean demoPayments;
  @Value("${app.support.zalo-url:}") String zaloUrl;

  GuestBookingController(BookingService booking,GuestBookingAccess access,Captcha captcha,
      org.springframework.jdbc.core.JdbcTemplate db){
    this.booking=booking;this.access=access;this.captcha=captcha;this.db=db;
  }

  @ModelAttribute
  void common(Model model,HttpServletRequest request){
    model.addAttribute("navPath",request.getRequestURI());
    model.addAttribute("holdMinutes",holdMinutes);
    model.addAttribute("demoPayments",demoPayments);
    model.addAttribute("zaloSupportUrl",zaloUrl);
    model.addAttribute("siteUrl",org.springframework.web.servlet.support.ServletUriComponentsBuilder.fromCurrentContextPath().toUriString());
    model.addAttribute("pageUrl",org.springframework.web.servlet.support.ServletUriComponentsBuilder.fromCurrentRequest().toUriString());
  }

  @GetMapping("/booking-lookup")
  String lookup(){return "booking-lookup";}

  @PostMapping("/booking-lookup")
  String lookup(@RequestParam String reference,@RequestParam String phone,
      @RequestParam(required=false) String accessCode,HttpServletRequest request,Model model){
    try{
      access.checkLookup(request);
      captcha.verify(request.getParameter("cf-turnstile-response"),request.getRemoteAddr());
      var found=booking.guestLookup(reference,phone,accessCode);
      access.grant(request.getSession(),found.id,found.guestAccessCode);
      return "redirect:/guest/bookings/"+found.id;
    }catch(Problem problem){
      model.addAttribute("lookupError",problem.getMessage());
      model.addAttribute("reference",Objects.toString(reference,""));
      model.addAttribute("accessCode",Objects.toString(accessCode,""));
      return "booking-lookup";
    }
  }

  @GetMapping("/guest/bookings/{id}")
  String detail(@PathVariable Long id,HttpSession session,Model model){
    access.require(session,id);
    var b=booking.guest(id);
    if(b.status.equals("PENDING_PAYMENT")&&!b.expiresAt.isAfter(booking.now()))b=booking.expire(id);
    fill(model,b,session);
    return "guest-booking";
  }

  @PostMapping("/api/v1/guest/bookings/{id}/transfer-reports")
  @ResponseBody ApiController.BookingView transfer(@PathVariable Long id,HttpSession session){
    access.require(session,id);
    return ApiController.BookingView.of(booking.reportTransferGuest(id));
  }

  @PostMapping("/api/v1/guest/bookings/{id}/cancellations")
  @ResponseBody ApiController.BookingView cancel(@PathVariable Long id,HttpSession session){
    access.require(session,id);
    return ApiController.BookingView.of(booking.cancelGuest(id));
  }

  @GetMapping("/api/v1/guest/bookings/{id}/access")
  @ResponseBody Map<String,String> accessInfo(@PathVariable Long id,HttpSession session){
    access.require(session,id);
    return Map.of("accessCode",access.accessCode(session,id),"supportUrl","/guest/bookings/"+id+"/support");
  }

  @GetMapping("/guest/bookings/{id}/support")
  String supportPage(@PathVariable Long id,HttpSession session,Model model){
    access.require(session,id);
    var b=booking.guest(id);
    model.addAttribute("booking",b);
    model.addAttribute("supportRequests",db.queryForList(
        "SELECT TOP 20 * FROM support_requests WHERE booking_id=? ORDER BY id DESC",id));
    return "guest-support";
  }

  @PostMapping("/guest/bookings/{id}/support")
  String support(@PathVariable Long id,@RequestParam String subject,@RequestParam String message,
      HttpSession session,org.springframework.web.servlet.mvc.support.RedirectAttributes flash){
    access.require(session,id);
    var b=booking.guest(id);
    subject=subject.trim();message=message.trim();
    if(subject.isEmpty()||subject.length()>160||message.isEmpty()||message.length()>3000)
      throw new Problem(400,"Nhập tiêu đề tối đa 160 ký tự và nội dung tối đa 3.000 ký tự.");
    var since=java.time.LocalDateTime.now(java.time.ZoneOffset.UTC).minusHours(1);
    int recent=db.queryForObject("SELECT COUNT(*) FROM support_requests WHERE booking_id=? AND created_at>?",
        Integer.class,id,since);
    if(recent>=5)throw new Problem(429,"Bạn đã gửi 5 yêu cầu trong một giờ. Vui lòng thử lại sau.");
    db.update("INSERT INTO support_requests(account_email,booking_id,subject,message,created_at) VALUES(?,?,?,?,?)",
        b.contactEmail,id,subject,message,java.time.LocalDateTime.now(java.time.ZoneOffset.UTC));
    flash.addFlashAttribute("guestSupportMessage","Đã gửi yêu cầu. Phản hồi sẽ hiển thị tại đơn này.");
    return "redirect:/guest/bookings/"+id+"/support";
  }

  private void fill(Model model,Booking b,HttpSession session){
    model.addAttribute("guestBooking",true);
    model.addAttribute("demoPayments",false);
    var safe=new Booking();
    safe.id=b.id;safe.reference=b.reference;safe.requestKey=b.requestKey;safe.accountId=b.accountId;
    safe.offerId=b.offerId;safe.offerTitle=b.offerTitle;safe.startDate=b.startDate;safe.guests=b.guests;
    safe.rooms=b.rooms;safe.nights=b.nights;safe.total=b.total;safe.status=b.status;
    safe.paymentStatus=b.paymentStatus;safe.createdAt=b.createdAt;safe.expiresAt=b.expiresAt;
    safe.policySnapshot=b.policySnapshot;safe.priceSnapshot=b.priceSnapshot;
    safe.contactName=maskName(b.contactName);
    safe.phone=maskPhone(b.phone);
    safe.contactEmail=maskEmail(b.contactEmail);
    model.addAttribute("booking",safe);
    model.addAttribute("displayContactName",maskName(b.contactName));
    model.addAttribute("displayPhone",maskPhone(b.phone));
    model.addAttribute("displayEmail",maskEmail(b.contactEmail));
    model.addAttribute("guestAccessCode",access.accessCode(session,b.id));
    model.addAttribute("bankTransfer",booking.bankDetails(b));
    model.addAttribute("items",booking.items(b.id));
    model.addAttribute("travelers",List.of());
    model.addAttribute("reviewSlots",List.of());
    model.addAttribute("history",booking.histories().findByBookingIdOrderByIdAsc(b.id));
    model.addAttribute("payments",booking.payments().findByBookingIdOrderByIdAsc(b.id));
  }

  private static String maskPhone(String phone){
    String digits=Objects.toString(phone,"").replaceAll("\\D","");
    return digits.length()<4?"••••":"••••••"+digits.substring(digits.length()-4);
  }
  private static String maskEmail(String email){
    String value=Objects.toString(email,"");int at=value.indexOf('@');
    return at<1?"••••":value.substring(0,1)+"••••"+value.substring(at);
  }
  private static String maskName(String name){
    String value=Objects.toString(name,"").trim();int space=value.lastIndexOf(' ');
    return space<0?value.substring(0,Math.min(1,value.length()))+"•••":"••• "+value.substring(space+1);
  }
}
