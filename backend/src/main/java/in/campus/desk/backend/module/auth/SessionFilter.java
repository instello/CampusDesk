package in.campus.desk.backend.module.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.WebUtils;

import java.io.IOException;
import java.util.Optional;
import java.util.function.Function;

/** Resolves only the cookie for the matched routes, leaving invalid sessions anonymous. */
public abstract class SessionFilter extends OncePerRequestFilter {
    private final RequestMatcher routes;
    private final String cookieName;
    private final String authority;
    private final Function<String, Optional<String>> sessionEmail;

    protected SessionFilter(RequestMatcher routes, String cookieName, String authority,
                            Function<String, Optional<String>> sessionEmail) {
        this.routes = routes;
        this.cookieName = cookieName;
        this.authority = authority;
        this.sessionEmail = sessionEmail;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !routes.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var cookie = WebUtils.getCookie(request, cookieName);
        if (cookie != null) {
            sessionEmail.apply(cookie.getValue()).ifPresent(email -> {
                var context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(email, null,
                        AuthorityUtils.createAuthorityList(authority)));
                SecurityContextHolder.setContext(context);
            });
        }
        chain.doFilter(request, response);
    }
}
