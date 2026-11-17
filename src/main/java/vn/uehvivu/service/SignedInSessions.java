package vn.uehvivu.service;

import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

/** Ends an account's open sessions, so a lock or a password reset applies now rather than at the next sign-in. */
@Component
public class SignedInSessions {
  private final SessionRegistry sessions;

  public SignedInSessions(SessionRegistry sessions) {
    this.sessions = sessions;
  }

  public void endAll(String email) {
    for (Object principal : sessions.getAllPrincipals())
      if (principal instanceof UserDetails user && user.getUsername().equals(email))
        sessions.getAllSessions(principal, false).forEach(SessionInformation::expireNow);
  }
}
