package vn.uehvivu.service;

import java.time.Duration;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

/**
 * Cloudflare Turnstile check for guest booking and order lookup. Off until TURNSTILE_SITE_KEY and
 * TURNSTILE_SECRET_KEY are both set; when on, a missing or rejected token, or no answer from Cloudflare, refuses the request.
 */
@Component
public class Captcha {
  private static final Logger log = LoggerFactory.getLogger(Captcha.class);
  static final String VERIFY_URL = "https://challenges.cloudflare.com/turnstile/v0/siteverify";
  private static final String REFUSED = "Vui lòng xác nhận bạn không phải robot rồi thử lại.";

  private final String siteKey;
  private final String secret;
  private final RestClient http;

  public Captcha(@Value("${app.captcha.site-key:}") String siteKey, @Value("${app.captcha.secret-key:}") String secret) {
    this.siteKey = siteKey.trim();
    this.secret = secret.trim();
    var timeouts = new SimpleClientHttpRequestFactory();
    timeouts.setConnectTimeout(Duration.ofSeconds(5));
    timeouts.setReadTimeout(Duration.ofSeconds(5));
    this.http = RestClient.builder().requestFactory(timeouts).build();
  }

  public boolean enabled() {
    return !siteKey.isEmpty() && !secret.isEmpty();
  }

  /** Shown in pages; blank while the check is off. */
  public String siteKey() {
    return enabled() ? siteKey : "";
  }

  public void verify(String token, String remoteIp) {
    if (!enabled()) return;
    if (token == null || token.isBlank() || token.length() > 2048) throw new Problem(400, REFUSED);
    var form = new LinkedMultiValueMap<String, String>();
    form.add("secret", secret);
    form.add("response", token);
    if (remoteIp != null) form.add("remoteip", remoteIp);
    Map<?, ?> answer;
    try {
      answer = http.post().uri(VERIFY_URL).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(Map.class);
    } catch (RuntimeException e) {
      log.warn("Turnstile check failed: {}", e.getMessage());
      throw new Problem(503, "Chưa kiểm tra được chống robot. Vui lòng thử lại sau ít phút.");
    }
    if (answer == null || !Boolean.TRUE.equals(answer.get("success"))) throw new Problem(400, REFUSED);
  }
}
