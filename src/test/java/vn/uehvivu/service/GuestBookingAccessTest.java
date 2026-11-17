package vn.uehvivu.service;

import static org.junit.jupiter.api.Assertions.*;

import java.time.*;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class GuestBookingAccessTest {
  @Test void oldAttemptsAreForgottenButRecentOnesStillCount() {
    var access = new GuestBookingAccess();
    var request = new MockHttpServletRequest();
    request.setRemoteAddr("203.0.113.7");
    for (int i = 0; i < 20; i++) access.checkLookup(request);
    access.forgetAttemptsBefore(Instant.now().minus(Duration.ofMinutes(30)));
    assertEquals(1, access.trackedAddresses());
    assertThrows(Problem.class, () -> access.checkLookup(request), "the 21st lookup inside the window is refused");
    access.forgetAttemptsBefore(Instant.now().plusSeconds(1));
    assertEquals(0, access.trackedAddresses());
    access.checkLookup(request);
  }
}
