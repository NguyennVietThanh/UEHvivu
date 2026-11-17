package vn.uehvivu.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.ui.Model;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import vn.uehvivu.service.Problem;

@ControllerAdvice(assignableTypes = {PageController.class, SupportController.class, AdminController.class, GuestBookingController.class})
public class PageErrors {
  private static final Logger log = LoggerFactory.getLogger(PageErrors.class);

  @ExceptionHandler(Problem.class)
  String problem(Problem e, Model model, jakarta.servlet.http.HttpServletResponse response) {
    response.setStatus(e.status);
    model.addAttribute("status", e.status);
    model.addAttribute("message", e.getMessage());
    return "error";
  }

  @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
  String invalidRequest(Exception e, Model model, jakarta.servlet.http.HttpServletResponse response) {
    response.setStatus(400);
    model.addAttribute("status", 400);
    model.addAttribute("message", "Thông tin trên đường dẫn không hợp lệ. Vui lòng kiểm tra và thử lại.");
    return "error";
  }

  @ExceptionHandler(DataAccessException.class)
  String database(DataAccessException e, Model model, jakarta.servlet.http.HttpServletResponse response) {
    log.error("Database error while rendering a page", e);
    response.setStatus(503);
    model.addAttribute("status", 503);
    model.addAttribute("message", "Dữ liệu đang tạm thời gián đoạn. Vui lòng thử lại sau ít phút.");
    return "error";
  }

  @ExceptionHandler(Exception.class)
  String unexpected(Exception e, Model model, jakarta.servlet.http.HttpServletResponse response) {
    log.error("Unhandled page error", e);
    response.setStatus(500);
    model.addAttribute("status", 500);
    model.addAttribute("message", "Hệ thống đang bận. Vui lòng thử lại sau ít phút.");
    return "error";
  }
}
