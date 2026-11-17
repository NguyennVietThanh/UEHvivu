package vn.uehvivu.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Values every page may show, so copy such as "giữ chỗ 15 phút" follows configuration instead of being typed in. */
@ControllerAdvice
public class GlobalModel {
  @Value("${app.hold-minutes}")
  int holdMinutes;

  @org.springframework.beans.factory.annotation.Autowired vn.uehvivu.service.Captcha captcha;

  /** Blank while the robot check is off, so pages render no widget. */
  @ModelAttribute("captchaSiteKey")
  String captchaSiteKey() {
    return captcha.siteKey();
  }

  @ModelAttribute("holdMinutes")
  int holdMinutes() {
    return holdMinutes;
  }
}
