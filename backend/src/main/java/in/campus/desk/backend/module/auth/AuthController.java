package in.campus.desk.backend.module.auth;

import in.campus.desk.backend.module.auth.dto.CodeRequest;
import in.campus.desk.backend.module.auth.dto.CodeResponse;
import in.campus.desk.backend.module.auth.dto.SessionResponse;
import in.campus.desk.backend.module.auth.dto.VerifyRequest;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication")
@RequiredArgsConstructor
class AuthController {
    private final AuthService auth;
    private final SessionCookies cookies;

    @PostMapping(path = "/code", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ApiResponse(responseCode = "202", description = "Accepts a code request without disclosing account access.", useReturnTypeSchema = true)
    @ResponseStatus(HttpStatus.ACCEPTED)
    CodeResponse requestCode(@Valid @RequestBody CodeRequest input) {
        auth.requestCode(input.email());
        return new CodeResponse("If eligible, you will receive a sign-in code.");
    }

    @PostMapping(path = "/verify", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ApiResponse(responseCode = "204", description = "Starts a shared session.")
    ResponseEntity<Void> verify(@Valid @RequestBody VerifyRequest input,
            @CookieValue(name = SessionCookies.SESSION, required = false) @Nullable String token) {
        return cookies.issue(auth.verify(input.email(), input.code(), token));
    }

    @PostMapping("/sign-out")
    @ApiResponse(responseCode = "204", description = "Ends the shared session.")
    ResponseEntity<Void> signOut(@CookieValue(name = SessionCookies.SESSION, required = false) @Nullable String token) {
        auth.signOut(token);
        return cookies.clear();
    }

    @ApiResponse(responseCode = "200", description = "Returns the account and current access.", useReturnTypeSchema = true)
    @GetMapping("/session")
    @SecurityRequirement(name = SessionCookies.SESSION)
    SessionResponse session(Principal principal) {
        return auth.session(principal.getName());
    }
}
