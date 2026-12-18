package in.campus.desk.backend.module.campus;

import in.campus.desk.backend.module.auth.SessionCookies;
import in.campus.desk.backend.module.campus.service.WorkspaceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Workspace", description = "Access an active campus membership.")
@RequiredArgsConstructor
public class WorkspaceController {
    private final WorkspaceService service;

    @Operation(summary = "Open a campus workspace by ID or slug")
    @SecurityRequirement(name = SessionCookies.SESSION)
    @ApiResponse(responseCode = "200", description = "Returns the campus and the signed-in member’s role.",
            useReturnTypeSchema = true)
    @ApiResponse(responseCode = "403", ref = "#/components/responses/ForbiddenProblem")
    @GetMapping("/api/campuses/{campus}")
    public WorkspaceService.Workspace openWorkspace(@AuthenticationPrincipal String email, @PathVariable String campus) {
        return service.open(email, campus);
    }
}
