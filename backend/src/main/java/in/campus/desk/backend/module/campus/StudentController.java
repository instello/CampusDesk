package in.campus.desk.backend.module.campus;

import in.campus.desk.backend.common.responses.ProblemResponse;
import in.campus.desk.backend.module.auth.SessionCookies;
import in.campus.desk.backend.module.campus.dto.Students.*;
import in.campus.desk.backend.module.campus.service.StudentService;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/campuses/{campus}/students")
@SecurityRequirement(name = SessionCookies.SESSION)
@ApiResponse(responseCode = "403", ref = "#/components/responses/ForbiddenProblem")
@ApiResponse(responseCode = "404", description = "The campus or student was not found.",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemResponse.class)))
@RequiredArgsConstructor
public class StudentController {
    private final StudentService service;

    @ApiResponse(responseCode = "200", description = "Students in the selected campus.", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequestProblem")
    @GetMapping
    public StudentPage listStudents(@AuthenticationPrincipal String email, @PathVariable String campus,
                                    @RequestParam(required = false) StudentStatus status,
                                    @RequestParam(defaultValue = "0") @Min(0) int page,
                                    @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.list(email, campus, status, page, size);
    }

    @ApiResponse(responseCode = "201", description = "Student created with active access.", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "409", description = "The campus already uses this USN or email.",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemResponse.class)))
    @PostMapping(consumes = "application/json")
    @ResponseStatus(HttpStatus.CREATED)
    public StudentView createStudent(@AuthenticationPrincipal String email, @PathVariable String campus,
                                     @Valid @RequestBody CreateStudent input) {
        return service.create(email, campus, input);
    }

    @ApiResponse(responseCode = "204", description = "Student access to this campus is disabled.")
    @PatchMapping(path = "/{student}", consumes = "application/json")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivateStudent(@AuthenticationPrincipal String email, @PathVariable String campus,
                                  @PathVariable UUID student, @Valid @RequestBody DeactivateStudent input) {
        service.deactivate(email, campus, student);
    }
}
