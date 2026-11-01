package vn.uehvivu.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import vn.uehvivu.service.AdminOverviewService;

/** Staff pages share a sidebar whose badges count waiting work, so every /admin page needs those counts. */
@ControllerAdvice
public class AdminModel {
  private final AdminOverviewService overview;

  public AdminModel(AdminOverviewService overview) {
    this.overview = overview;
  }

  @ModelAttribute
  public void todo(HttpServletRequest request, Model m) {
    String path = request.getRequestURI();
    if (!path.startsWith("/admin")) return;
    m.addAttribute("todo", overview.todo());
    if (path.equals("/admin")) m.addAttribute("overview", overview.overview());
  }
}
