package in.campus.desk.backend.module.auth;

import in.campus.desk.backend.module.auth.dto.CodeRequest;
import in.campus.desk.backend.module.auth.dto.CsrfResponse;
import in.campus.desk.backend.module.auth.dto.SessionResponse;
import in.campus.desk.backend.module.auth.dto.VerifyRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.Duration;

/**
 * Exposes platform admin sign-in and sign-out over HTTP. Spring Security validates
 * CSRF tokens on POST requests and requires an active admin session for the session endpoint.
 */
@RestController
@RequestMapping("/api/platform/auth")
@Tag(name = "PlatformAuth", description = "Platform admin authentication.")
class AuthController {
    static final String SESSION_COOKIE = "platform_session";

    private final AuthService auth;
    private final boolean secureCookie;

    AuthController(AuthService auth, @Value("${campusdesk.platform.secure-cookie}") boolean secureCookie) {
        this.auth = auth;
        this.secureCookie = secureCookie;
    }

    /**
     * Issues the CSRF cookie and returns the token clients send as {@code X-XSRF-TOKEN}.
     */
    @Operation(summary = "Get a CSRF token")
    @GetMapping("/csrf")
    CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getToken());
    }

    /**
     * Accepts a validated email and returns the same confirmation for eligible and ineligible addresses.
     * The service sends a code only to an active platform admin.
     */
    @Operation(summary = "Request a platform sign-in code")
    @PostMapping(path = "/code", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    ResponseEntity<Void> requestCode(@Valid @RequestBody CodeRequest input, HttpServletRequest request) {
        auth.requestCode(input.email(), request.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }

    /**
     * Verifies the email code and returns the new session in the HTTP-only cookie.
     * If the request supplies an existing session cookie, successful verification revokes that session.
     */
    @Operation(summary = "Verify a platform sign-in code")
    @PostMapping(path = "/verify", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Void> verify(@Valid @RequestBody VerifyRequest input, HttpServletRequest request,
                                @CookieValue(name = SESSION_COOKIE, required = false) String previousToken) {
        String token = auth.verify(input.email(), input.code(), request.getRemoteAddr(), previousToken);
        return sessionCookie(token, AuthService.SESSION_LIFETIME);
    }

    /**
     * Revokes the supplied session and expires its cookie. Returns success when there is no active session.
     */
    @Operation(summary = "Sign out of the current session")
    @PostMapping("/sign-out")
    ResponseEntity<Void> signOut(@CookieValue(name = SESSION_COOKIE, required = false) String token) {
        auth.signOut(token);
        return sessionCookie("", Duration.ZERO);
    }

    /**
     * Returns the authenticated platform admin’s email from the security principal.
     */
    @Operation(summary = "Get the current platform admin session")
    @GetMapping("/session")
    SessionResponse session(Principal admin) {
        return new SessionResponse(admin.getName());
    }

    private ResponseEntity<Void> sessionCookie(String value, Duration maxAge) {
        ResponseCookie cookie = ResponseCookie.from(SESSION_COOKIE, value)
                .httpOnly(true).secure(secureCookie).sameSite("Lax").path("/").maxAge(maxAge).build();
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie.toString()).build();
    }
}
