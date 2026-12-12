package in.campus.desk.backend.module.auth;

import in.campus.desk.backend.common.responses.ProblemCode;
import in.campus.desk.backend.common.responses.ProblemResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.WebUtils;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
class PlatformSecurity {
    @Bean
    @Order(1)
    SecurityFilterChain platform(HttpSecurity http, AuthService auth, ObjectMapper mapper,
                                 @Value("${campusdesk.platform.secure-cookie}") boolean secureCookie) {

        CookieCsrfTokenRepository csrf = new CookieCsrfTokenRepository();
        csrf.setCookieCustomizer(cookie -> cookie.secure(secureCookie).sameSite("Lax").path("/"));

        return http.securityMatcher("/api/platform/**")
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .csrf(config -> config.csrfTokenRepository(csrf))
                .addFilterBefore(new SessionFilter(auth), AnonymousAuthenticationFilter.class)
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) ->
                                problem(mapper, request, response, HttpStatus.UNAUTHORIZED, "Platform sign-in is required."))
                        .accessDeniedHandler((request, response, exception) ->
                                problem(mapper, request, response, HttpStatus.FORBIDDEN, "Access denied.")))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.GET, "/api/platform/auth/csrf").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/platform/auth/code",
                                "/api/platform/auth/verify", "/api/platform/auth/sign-out").permitAll()
                        .anyRequest().hasRole("PLATFORM_ADMIN"))
                .build();
    }

    @Bean
    SecurityFilterChain otherRoutes(HttpSecurity http) {
        return http.csrf(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .build();
    }

    private static void problem(ObjectMapper mapper, HttpServletRequest request, HttpServletResponse response,
                                HttpStatus status, String detail) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), new ProblemResponse(status.getReasonPhrase(),
                status.value(), detail, request.getRequestURI(), ProblemCode.resolve(status, null)));
    }

    private static final class SessionFilter extends OncePerRequestFilter {
        private final AuthService auth;

        private SessionFilter(AuthService auth) {
            this.auth = auth;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            var cookie = WebUtils.getCookie(request, AuthController.SESSION_COOKIE);
            if (cookie != null) {
                auth.sessionEmail(cookie.getValue()).ifPresent(email -> {
                    var context = SecurityContextHolder.createEmptyContext();
                    context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(email, null,
                            AuthorityUtils.createAuthorityList("ROLE_PLATFORM_ADMIN")));
                    SecurityContextHolder.setContext(context);
                });
            }
            chain.doFilter(request, response);
        }
    }
}
