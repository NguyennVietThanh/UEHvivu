package vn.uehvivu.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Values every page may show, so copy such as "giữ chỗ 15 phút" follows configuration instead of being typed in. */
@ControllerAdvice
public class GlobalModel {
  @Value("${app.hold-minutes}")
  int holdMinutes;

  @ModelAttribute("holdMinutes")
  int holdMinutes() {
    return holdMinutes;
  }
}
