package in.campus.desk.backend.module.platformAuth;

import in.campus.desk.backend.module.auth.SessionCookies;
import in.campus.desk.backend.module.auth.dto.CodeRequest;
import in.campus.desk.backend.module.platformAuth.dto.SessionResponse;
import in.campus.desk.backend.module.auth.dto.VerifyRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

/**
 * Exposes platform admin sign-in and sign-out over HTTP. Spring Security validates
 * CSRF tokens on POST requests and requires an active admin session for the session endpoint.
 */
@RestController
@RequestMapping("/api/platform/auth")
@Tag(name = "PlatformAuth", description = "Platform admin authentication.")
@RequiredArgsConstructor
class AuthController {
    private final AuthService auth;
    private final SessionCookies cookies;

    /**
     * Accepts a validated email and returns the same confirmation for eligible and ineligible addresses.
     * The service sends a code only to an active platform admin.
     */
    @Operation(summary = "Request a platform sign-in code")
    @ApiResponse(responseCode = "204",
            description = "Queues a code for active platform admins without revealing account eligibility.")
    @PostMapping(path = "/code", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Void> requestCode(@Valid @RequestBody CodeRequest input, HttpServletRequest request) {
        auth.requestCode(input.email(), request.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }

    /**
     * Verifies the email code and returns the new session in the HTTP-only cookie.
     * If the request supplies an existing session cookie, successful verification revokes that session.
     */
    @Operation(summary = "Verify a platform sign-in code")
    @ApiResponse(responseCode = "204",
            description = "The code was verified. Sets the HttpOnly platform_session cookie for eight hours.")
    @PostMapping(path = "/verify", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Void> verify(@Valid @RequestBody VerifyRequest input, HttpServletRequest request,
                                @CookieValue(name = SessionCookies.PLATFORM, required = false) String previousToken) {
        String token = auth.verify(input.email(), input.code(), request.getRemoteAddr(), previousToken);
        return cookies.issue(SessionCookies.PLATFORM, token);
    }

    /**
     * Revokes the supplied session and expires its cookie. Returns success when there is no active session.
     */
    @Operation(summary = "Sign out of the current session")
    @ApiResponse(responseCode = "204",
            description = "Clears the platform_session cookie and revokes the platform admin session if present.")
    @PostMapping("/sign-out")
    ResponseEntity<Void> signOut(@CookieValue(name = SessionCookies.PLATFORM, required = false) String token) {
        auth.signOut(token);
        return cookies.clear(SessionCookies.PLATFORM);
    }

    /**
     * Returns the authenticated platform admin’s email from the security principal.
     */
    @Operation(summary = "Get the current platform admin session")
    @SecurityRequirement(name = SessionCookies.PLATFORM)
    @ApiResponse(responseCode = "200",
            description = "Returns the email of the signed-in platform admin.",
            useReturnTypeSchema = true)
    @GetMapping("/session")
    SessionResponse session(Principal admin) {
        return new SessionResponse(admin.getName());
    }
}
