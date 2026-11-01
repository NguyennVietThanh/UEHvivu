package vn.uehvivu.web;

import java.security.Principal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.uehvivu.service.Problem;

@Controller
public class SupportController {
  private final JdbcTemplate db;
  public SupportController(JdbcTemplate db) { this.db = db; }

  @GetMapping("/account/support")
  public String mine(Principal p, Model m) {
    m.addAttribute("requests", db.queryForList("SELECT TOP 50 * FROM support_requests WHERE account_email=? ORDER BY id DESC", p.getName()));
    m.addAttribute("supportAdmin", false);
    return "support";
  }

  @PostMapping("/account/support")
  public String create(Principal p, @RequestParam String subject, @RequestParam String message, RedirectAttributes flash) {
    subject = subject.trim(); message = message.trim();
    if (subject.isEmpty() || subject.length()>160 || message.isEmpty() || message.length()>3000) {
      flash.addFlashAttribute("supportError", "Nhập tiêu đề tối đa 160 ký tự và nội dung tối đa 3.000 ký tự.");
      return "redirect:/account/support";
    }
    int recent = db.queryForObject("SELECT COUNT(*) FROM support_requests WHERE account_email=? AND created_at>?", Integer.class, p.getName(), LocalDateTime.now(ZoneOffset.UTC).minusHours(1));
    if (recent >= 5) {
      flash.addFlashAttribute("supportError", "Bạn đã gửi 5 yêu cầu trong một giờ. Vui lòng chờ trước khi gửi tiếp.");
      return "redirect:/account/support";
    }
    db.update("INSERT INTO support_requests(account_email,subject,message,created_at) VALUES(?,?,?,?)", p.getName(),subject,message,LocalDateTime.now(ZoneOffset.UTC));
    flash.addFlashAttribute("supportMessage", "Đã gửi yêu cầu. Bạn có thể theo dõi phản hồi tại đây.");
    return "redirect:/account/support";
  }

  @GetMapping("/admin/support")
  public String inbox(Model m) {
    m.addAttribute("requests", db.queryForList("SELECT TOP 100 * FROM support_requests ORDER BY CASE WHEN replied_at IS NULL THEN 0 ELSE 1 END, id DESC"));
    m.addAttribute("supportAdmin", true);
    return "admin-support";
  }

  @PostMapping("/admin/support/{id}/reply")
  public String reply(@PathVariable Long id, @RequestParam String reply, RedirectAttributes flash) {
    reply=reply.trim();
    if(reply.isEmpty() || reply.length()>3000) {
      flash.addFlashAttribute("supportError", "Phản hồi phải từ 1 đến 3.000 ký tự.");
      return "redirect:/admin/support";
    }
    if(db.update("UPDATE support_requests SET reply=?,replied_at=? WHERE id=?",reply,LocalDateTime.now(ZoneOffset.UTC),id)==0) throw new Problem(404,"Không tìm thấy yêu cầu");
    flash.addFlashAttribute("supportMessage","Đã lưu phản hồi cho khách hàng.");
    return "redirect:/admin/support";
  }
}
