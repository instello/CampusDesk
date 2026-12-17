package in.campus.desk.backend.module.campus;

import in.campus.desk.backend.module.auth.SessionCookies;
import in.campus.desk.backend.module.auth.dto.CodeRequest;
import in.campus.desk.backend.module.campus.service.CampusAuthService;
import in.campus.desk.backend.module.auth.dto.VerifyRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/campus-access/auth")
@Tag(name = "CampusAuth", description = "Campus setup authentication.")
@RequiredArgsConstructor
class CampusAuthController {
    private final CampusAuthService auth;
    private final SessionCookies cookies;

    public record CodeResponse(String message) {}

    @Operation(summary = "Request a campus setup code")
    @PostMapping(path = "/code", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    CodeResponse requestCode(@Valid @RequestBody CodeRequest input, HttpServletRequest request) {
        auth.requestCode(input.email(), request.getRemoteAddr());
        return new CodeResponse("If eligible, you will receive a sign-in code.");
    }

    /**
     * Verifies the email code and returns the new session in the HTTP-only cookie.
     * If the request supplies an existing session cookie, successful verification revokes that session.
     */
    @Operation(summary = "Verify a campus setup code")
    @PostMapping(path = "/verify", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Void> verify(@Valid @RequestBody VerifyRequest input, HttpServletRequest request,
                                @CookieValue(name = SessionCookies.CAMPUS_SETUP, required = false) @Nullable String previousToken) {
        String token = auth.verify(input.email(), input.code(), request.getRemoteAddr(), previousToken);
        return cookies.issue(SessionCookies.CAMPUS_SETUP, token);
    }

    /**
     * Revokes the supplied session and expires its cookie. Returns success when there is no active session.
     */
    @Operation(summary = "Sign out of campus setup")
    @PostMapping("/sign-out")
    ResponseEntity<Void> signOut(@CookieValue(name = SessionCookies.CAMPUS_SETUP, required = false) @Nullable String token) {
        auth.signOut(token);
        return cookies.clear(SessionCookies.CAMPUS_SETUP);
    }
}
