package in.campus.desk.backend.module.auth;

import in.campus.desk.backend.common.responses.ProblemCode;
import in.campus.desk.backend.common.responses.ProblemResponse;
import in.campus.desk.backend.module.campus.CampusSessionFilter;
import in.campus.desk.backend.module.campus.WorkspaceSessionFilter;
import in.campus.desk.backend.module.campus.service.WorkspaceService;
import in.campus.desk.backend.module.campus.service.CampusAuthService;
import in.campus.desk.backend.module.platformAuth.AuthService;
import in.campus.desk.backend.module.platformAuth.PlatformSessionFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
public class SecurityConfig {
    @Bean
    SessionCookies sessionCookies(@Value("${campusdesk.platform.secure-cookie}") boolean secureCookie) {
        return new SessionCookies(secureCookie);
    }

    @Bean
    @Order(1)
    SecurityFilterChain authentication(HttpSecurity http, AuthService platformAuth, CampusAuthService campusAuth,
                                       WorkspaceService workspace, ObjectMapper mapper, SessionCookies cookies) {
        var paths = PathPatternRequestMatcher.withDefaults();
        var memberRoute = paths.matcher(HttpMethod.GET, "/api/campuses/{campus}");
        var platform = paths.matcher("/api/platform/**");
        var campusRequests = new OrRequestMatcher(
                paths.matcher(HttpMethod.GET, "/api/campus-access/requests"),
                paths.matcher(HttpMethod.POST, "/api/campus-access/requests"),
                paths.matcher(HttpMethod.POST, "/api/campus-access/requests/{request}/reply"));
        var csrf = new CookieCsrfTokenRepository();
        csrf.setCookieCustomizer(cookie -> cookie.secure(cookies.secure()).sameSite("Lax").path("/"));

        return http.securityMatcher(new OrRequestMatcher(platform, paths.matcher("/api/campus-access/**"),
                        paths.matcher("/api/auth/**"), paths.matcher("/api/campuses/**"), paths.matcher(CsrfController.PATH)))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .csrf(config -> config.csrfTokenRepository(csrf))
                .addFilterBefore(new PlatformSessionFilter(platformAuth, platform), AnonymousAuthenticationFilter.class)
                .addFilterBefore(new CampusSessionFilter(campusAuth, campusRequests), AnonymousAuthenticationFilter.class)
                .addFilterBefore(new WorkspaceSessionFilter(workspace, memberRoute), AnonymousAuthenticationFilter.class)
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) ->
                                problem(mapper, request, response, HttpStatus.UNAUTHORIZED, "Sign-in is required."))
                        .accessDeniedHandler((request, response, exception) ->
                                problem(mapper, request, response, HttpStatus.FORBIDDEN, "Access denied.")))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.GET, CsrfController.PATH).permitAll()
                        .requestMatchers(HttpMethod.POST,
                                "/api/auth/code", "/api/auth/verify", "/api/auth/sign-out",
                                "/api/platform/auth/code", "/api/platform/auth/verify", "/api/platform/auth/sign-out",
                                "/api/campus-access/auth/code", "/api/campus-access/auth/verify",
                                "/api/campus-access/auth/sign-out").permitAll()
                        .requestMatchers(memberRoute).hasRole("CAMPUS_MEMBER")
                        .requestMatchers(platform).hasRole(PlatformSessionFilter.ROLE)
                        .requestMatchers(campusRequests).hasRole(CampusSessionFilter.ROLE)
                        .anyRequest().denyAll())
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
}
