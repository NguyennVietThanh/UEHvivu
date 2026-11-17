package vn.uehvivu.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.*;
import java.nio.charset.StandardCharsets;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UriUtils;
import vn.uehvivu.repository.AccountRepository;

@Configuration
public class SecurityConfig {
  /**
   * Scripts only from this site and Cloudflare Turnstile; fonts from Google Fonts; images may also be bank QR codes
   * (VietQR), data: URIs and local previews (blob:). Inline styles stay allowed because templates and scripts set them.
   */
  static final String CONTENT_SECURITY_POLICY =
      "default-src 'self'; script-src 'self' https://challenges.cloudflare.com; "
          + "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; font-src 'self' https://fonts.gstatic.com; "
          + "img-src 'self' data: blob: https://img.vietqr.io; connect-src 'self'; frame-src https://challenges.cloudflare.com; "
          + "frame-ancestors 'none'; base-uri 'self'; form-action 'self'; object-src 'none'";

  /** Accepts only same-site paths such as /offers/1; never //host, /\host or absolute URLs. */
  public static boolean isLocalPath(String path) {
    return path != null && path.matches("/(?![/\\\\])\\S*");
  }

  /** Appends the return path as ?next=...; values that are not local paths are dropped. */
  public static String withNext(String url, String next) {
    if (!isLocalPath(next)) return url;
    return url
        + (url.contains("?") ? "&" : "?")
        + "next="
        + UriUtils.encodeQueryParam(next, StandardCharsets.UTF_8);
  }

  static SavedRequestAwareAuthenticationSuccessHandler returnToNext(LoginThrottle throttle) {
    // A request saved by a protected page still wins; "next" covers explicit login links.
    var handler =
        new SavedRequestAwareAuthenticationSuccessHandler() {
          @Override
          public void onAuthenticationSuccess(
              HttpServletRequest request,
              HttpServletResponse response,
              org.springframework.security.core.Authentication authentication)
              throws java.io.IOException, jakarta.servlet.ServletException {
            throttle.succeeded(request);
            super.onAuthenticationSuccess(request, response, authentication);
          }

          @Override
          protected String determineTargetUrl(
              HttpServletRequest request, HttpServletResponse response) {
            String next = request.getParameter("next");
            return isLocalPath(next) ? next : super.determineTargetUrl(request, response);
          }
        };
    handler.setDefaultTargetUrl("/");
    return handler;
  }

  @Bean
  PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  UserDetailsService users(AccountRepository accounts, vn.uehvivu.service.EmailVerification verification) {
    return email ->
        accounts
            .findByEmail(email.toLowerCase().trim())
            .map(a -> User.withUsername(a.email).password(a.password).roles(a.role).accountLocked(a.locked)
                // An unconfirmed sign-up waits for its email link, but only while email can be sent.
                .disabled(verification.required() && !a.emailVerified).build())
            .orElseThrow(() -> new UsernameNotFoundException("Tài khoản không tồn tại"));
  }

  /** Checks the lock only after the password matched, so a wrong password never reveals that an account is locked. */
  @Bean
  org.springframework.security.authentication.dao.DaoAuthenticationProvider authenticationProvider(
      UserDetailsService users, PasswordEncoder encoder) {
    var provider = new org.springframework.security.authentication.dao.DaoAuthenticationProvider(users);
    provider.setPasswordEncoder(encoder);
    provider.setPreAuthenticationChecks(user -> {});
    provider.setPostAuthenticationChecks(new org.springframework.security.authentication.AccountStatusUserDetailsChecker());
    return provider;
  }

  /** Tracks signed-in sessions so locking an account can end them at once. */
  @Bean
  org.springframework.security.core.session.SessionRegistry sessionRegistry() {
    return new org.springframework.security.core.session.SessionRegistryImpl();
  }

  @Bean
  org.springframework.security.web.session.HttpSessionEventPublisher httpSessionEventPublisher() {
    return new org.springframework.security.web.session.HttpSessionEventPublisher();
  }

  /** Refuses login attempts from an address that is currently throttled. */
  static OncePerRequestFilter refuseThrottledLogins(LoginThrottle throttle) {
    var loginPost = new AntPathRequestMatcher("/login", "POST");
    return new OncePerRequestFilter() {
      @Override
      protected void doFilterInternal(
          HttpServletRequest request, HttpServletResponse response, FilterChain chain)
          throws java.io.IOException, jakarta.servlet.ServletException {
        if (loginPost.matches(request) && throttle.blocked(request)) {
          response.sendRedirect(
              withNext(request.getContextPath() + "/login?locked", request.getParameter("next")));
          return;
        }
        chain.doFilter(request, response);
      }
    };
  }

  @Bean
  SecurityFilterChain filter(
      HttpSecurity http, LoginThrottle throttle, org.springframework.security.core.session.SessionRegistry sessions)
      throws Exception {
    http.authorizeHttpRequests(
            a ->
                // Customer-care staff see orders and customers and answer chat and support; the rest of /admin is for administrators.
                a.requestMatchers(HttpMethod.GET, "/admin", "/admin/bookings/*", "/admin/customers", "/admin/customers/*",
                        "/admin/support", "/api/v1/admin/bookings", "/api/v1/admin/chat", "/api/v1/admin/chat/messages",
                        "/api/v1/admin/chat/state")
                    .hasAnyRole("ADMIN", "STAFF")
                    .requestMatchers(HttpMethod.POST, "/admin/support/*/reply", "/api/v1/admin/notes",
                        "/api/v1/admin/chat/messages")
                    .hasAnyRole("ADMIN", "STAFF")
                    .requestMatchers("/admin/**", "/api/v1/admin/**")
                    .hasRole("ADMIN")
                    .requestMatchers(HttpMethod.POST,"/api/v1/bookings","/api/v1/bookings/cart")
                    .permitAll()
                    .requestMatchers("/booking-lookup","/guest/**","/api/v1/guest/**")
                    .permitAll()
                    .requestMatchers("/bookings/**", "/api/v1/bookings/**", "/account/**", "/api/v1/account/**")
                    .authenticated()
                    .anyRequest()
                    .permitAll())
        .addFilterBefore(
            refuseThrottledLogins(throttle), UsernamePasswordAuthenticationFilter.class)
        .formLogin(
            f ->
                f.loginPage("/login")
                    .successHandler(returnToNext(throttle))
                    .failureHandler(
                        (req, res, ex) -> {
                          throttle.failed(req);
                          boolean locked = ex instanceof org.springframework.security.authentication.LockedException;
                          boolean unconfirmed = ex instanceof org.springframework.security.authentication.DisabledException;
                          res.sendRedirect(
                              withNext(
                                  req.getContextPath() + (locked ? "/login?disabled" : unconfirmed ? "/login?unverified" : "/login?error"),
                                  req.getParameter("next")));
                        })
                    .permitAll())
        // Unlimited sessions per user, but registered so a lock or a password reset can end them.
        .sessionManagement(s -> s.maximumSessions(-1).sessionRegistry(sessions).expiredUrl("/login?ended"))
        .logout(l -> l.logoutSuccessUrl("/"))
        // Spring already sends nosniff, X-Frame-Options DENY and HSTS over https; these add the rest.
        .headers(
            h ->
                h.contentSecurityPolicy(c -> c.policyDirectives(CONTENT_SECURITY_POLICY))
                    .referrerPolicy(
                        r ->
                            r.policy(
                                org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy
                                    .STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                    .addHeaderWriter(
                        new org.springframework.security.web.header.writers.StaticHeadersWriter(
                            "Permissions-Policy", "camera=(), microphone=(), geolocation=(), payment=(), usb=()")))
        .exceptionHandling(
            e ->
                e.defaultAuthenticationEntryPointFor(
                    (req, res, ex) -> {
                      res.setStatus(401);
                      res.setContentType("application/json;charset=UTF-8");
                      res.getWriter().write("{\"message\":\"Vui lòng đăng nhập để tiếp tục\"}");
                    },
                    new AntPathRequestMatcher("/api/**")));
    return http.build();
  }
}
