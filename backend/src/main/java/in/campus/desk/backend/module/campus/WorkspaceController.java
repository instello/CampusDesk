package in.campus.desk.backend.module.campus;

import in.campus.desk.backend.module.auth.SessionCookies;
import in.campus.desk.backend.module.auth.dto.CodeRequest;
import in.campus.desk.backend.module.auth.dto.CodeResponse;
import in.campus.desk.backend.module.auth.dto.VerifyRequest;
import in.campus.desk.backend.module.campus.service.WorkspaceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Workspace", description = "Sign in to an existing campus membership.")
@RequiredArgsConstructor
public class WorkspaceController {
    private final WorkspaceService service;
    private final SessionCookies cookies;

    @Operation(summary = "Request a campus member sign-in code")
    @ApiResponse(responseCode = "202", description = "Accepts the request without disclosing membership.",
            useReturnTypeSchema = true)
    @PostMapping(path = "/api/auth/code", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CodeResponse requestMemberCode(@Valid @RequestBody CodeRequest input, HttpServletRequest request) {
        service.requestCode(input.email(), request.getRemoteAddr());
        return new CodeResponse("If eligible, you will receive a sign-in code.");
    }

    @Operation(summary = "Verify a campus member sign-in code")
    @ApiResponse(responseCode = "204", description = "Starts a member session and sets the HttpOnly session cookie.")
    @PostMapping(path = "/api/auth/verify", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> verifyMemberCode(@Valid @RequestBody VerifyRequest input, HttpServletRequest request,
            @CookieValue(name = SessionCookies.WORKSPACE, required = false) @Nullable String previous) {
        return cookies.issue(SessionCookies.WORKSPACE,
                service.verify(input.email(), input.code(), request.getRemoteAddr(), previous));
    }

    @Operation(summary = "Sign out of the campus workspace")
    @ApiResponse(responseCode = "204", description = "Revokes the member session and clears its cookie.")
    @PostMapping("/api/auth/sign-out")
    public ResponseEntity<Void> signOutMember(
            @CookieValue(name = SessionCookies.WORKSPACE, required = false) @Nullable String token) {
        service.signOut(token);
        return cookies.clear(SessionCookies.WORKSPACE);
    }

    @Operation(summary = "Open a campus workspace by slug")
    @SecurityRequirement(name = SessionCookies.WORKSPACE)
    @ApiResponse(responseCode = "200", description = "Returns the campus and the signed-in member’s role.",
            useReturnTypeSchema = true)
    @ApiResponse(responseCode = "403", ref = "#/components/responses/ForbiddenProblem")
    @GetMapping("/api/campuses/{campus}")
    public WorkspaceService.Workspace openWorkspace(@AuthenticationPrincipal String email, @PathVariable String campus) {
        return service.open(email, campus);
    }
}
