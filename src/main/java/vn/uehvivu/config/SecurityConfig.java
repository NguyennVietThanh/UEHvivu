package vn.uehvivu.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.*;
import java.nio.charset.StandardCharsets;
import org.springframework.context.annotation.*;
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
  UserDetailsService users(AccountRepository accounts) {
    return email ->
        accounts
            .findByEmail(email.toLowerCase().trim())
            .map(a -> User.withUsername(a.email).password(a.password).roles(a.role).build())
            .orElseThrow(() -> new UsernameNotFoundException("Tài khoản không tồn tại"));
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
  SecurityFilterChain filter(HttpSecurity http, LoginThrottle throttle) throws Exception {
    http.authorizeHttpRequests(
            a ->
                a.requestMatchers("/admin/**", "/api/v1/admin/**")
                    .hasRole("ADMIN")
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
                          res.sendRedirect(
                              withNext(
                                  req.getContextPath() + "/login?error",
                                  req.getParameter("next")));
                        })
                    .permitAll())
        .logout(l -> l.logoutSuccessUrl("/"))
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
