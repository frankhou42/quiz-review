package quiz;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** A session cookie after signing in, and a CSRF token for every change. */
@Configuration
public class Security {
  @Bean
  PasswordEncoder passwords() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  UserDetailsService learners(JdbcClient db) {
    return name ->
        db.sql("SELECT name, password FROM learner WHERE name = ?")
            .param(name)
            .query((r, n) -> User.withUsername(r.getString(1)).password(r.getString(2)).build())
            .optional()
            .orElseThrow(() -> new UsernameNotFoundException("unknown"));
  }

  @Bean
  SecurityFilterChain rules(HttpSecurity http) throws Exception {
    return http.authorizeHttpRequests(
            a ->
                a.requestMatchers("/api/csrf", "/api/login")
                    .permitAll()
                    .requestMatchers("/api/**")
                    .authenticated()
                    .requestMatchers(HttpMethod.GET, "/", "/index.html", "/assets/**")
                    .permitAll()
                    .anyRequest()
                    .denyAll())
        .formLogin(
            f ->
                f.loginPage("/")
                    .loginProcessingUrl("/api/login")
                    .successHandler((q, r, who) -> r.setStatus(HttpServletResponse.SC_NO_CONTENT))
                    .failureHandler((q, r, e) -> say(r, 401, "The name or the password is wrong.")))
        .logout(
            l ->
                l.logoutUrl("/api/logout")
                    .logoutSuccessHandler(
                        (q, r, who) -> r.setStatus(HttpServletResponse.SC_NO_CONTENT)))
        .exceptionHandling(
            e ->
                e.authenticationEntryPoint((q, r, x) -> say(r, 401, "Please sign in."))
                    .accessDeniedHandler(
                        (q, r, x) -> say(r, 403, "Your page is out of date. Please reload it.")))
        .headers(
            h ->
                h.contentSecurityPolicy(
                    c ->
                        c.policyDirectives(
                            "default-src 'none'; script-src 'self'; style-src 'self';"
                                + " img-src 'self' data:; connect-src 'self'; base-uri 'none';"
                                + " form-action 'none'; frame-ancestors 'none'")))
        .build();
  }

  private static void say(HttpServletResponse r, int status, String message) throws IOException {
    r.setStatus(status);
    r.setContentType("application/json;charset=UTF-8");
    r.getWriter().write("{\"message\": \"" + message + "\"}"); // only the fixed texts above
  }

  @RestController
  static class Tokens {
    record Token(String header, String token) {}

    @GetMapping("/api/csrf")
    Token csrf(CsrfToken t) {
      return new Token(t.getHeaderName(), t.getToken());
    }
  }
}
