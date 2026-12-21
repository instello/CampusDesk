package in.campus.desk.backend.module.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.WebUtils;

/** Resolve the shared account once per request and check its current platform grant. */
@lombok.RequiredArgsConstructor
public class SessionFilter extends OncePerRequestFilter {
  private final AuthService auth;
  private final RequestAttributeSecurityContextRepository contexts;

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    var cookie = WebUtils.getCookie(request, SessionCookies.SESSION);
    if (cookie != null) {
      auth.sessionEmail(cookie.getValue())
          .ifPresent(
              email -> {
                var context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(
                    UsernamePasswordAuthenticationToken.authenticated(
                        email,
                        null,
                        AuthorityUtils.createAuthorityList(
                            auth.isAdmin(email) ? "ROLE_PLATFORM_ADMIN" : "ROLE_ACCOUNT")));
                SecurityContextHolder.setContext(context);
                // Preserve authentication for the async completion dispatch of this request only.
                contexts.saveContext(context, request, response);
              });
    }
    chain.doFilter(request, response);
  }
}
