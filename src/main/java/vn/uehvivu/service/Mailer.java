package vn.uehvivu.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** Plain-text email from UEHvivu. Off until MAIL_USERNAME and MAIL_PASSWORD are set; a failed send is logged, never thrown. */
@Component
public class Mailer {
  private static final Logger log = LoggerFactory.getLogger(Mailer.class);
  private final ObjectProvider<JavaMailSender> sender;
  private final boolean enabled;
  private final String from;
  private final String siteUrl;

  public Mailer(
      ObjectProvider<JavaMailSender> sender,
      @Value("${spring.mail.username:}") String username, @Value("${spring.mail.password:}") String password,
      @Value("${app.mail.from:}") String from, @Value("${app.public-url:}") String siteUrl) {
    this.sender = sender;
    this.enabled = !username.isBlank() && !password.isBlank();
    this.from = from.isBlank() ? username : from;
    this.siteUrl = siteUrl.replaceAll("/+$", "");
  }

  public boolean enabled() {
    return enabled;
  }

  /** The configured public address without a trailing slash, or blank. */
  public String siteUrl() {
    return siteUrl;
  }

  /** Returns whether the server accepted the message. */
  public boolean send(String to, String subject, String text) {
    if (!enabled) return false;
    var message = new SimpleMailMessage();
    message.setFrom("UEHvivu <" + from + ">");
    message.setTo(to);
    message.setSubject(subject);
    message.setText(text);
    try {
      sender.getObject().send(message);
      return true;
    } catch (RuntimeException e) {
      log.warn("Could not email \"{}\" to {}: {}", subject, to, e.getMessage());
      return false;
    }
  }
}
