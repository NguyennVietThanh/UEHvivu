package vn.uehvivu.config;

import org.slf4j.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.uehvivu.service.BookingService;

@Component
public class ExpiryJob {
  private final BookingService service;
  private static final Logger log = LoggerFactory.getLogger(ExpiryJob.class);

  public ExpiryJob(BookingService s) {
    service = s;
  }

  @Scheduled(fixedDelay = 30000)
  public void run() {
    for (var b :
        service.bookings().findByStatusAndExpiresAtBefore("PENDING_PAYMENT", service.now())) {
      try {
        service.expire(b.id);
      } catch (Exception e) {
        log.warn("Could not expire booking {}", b.id, e);
      }
    }
  }
}
