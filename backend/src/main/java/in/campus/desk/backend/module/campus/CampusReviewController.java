package in.campus.desk.backend.module.campus;

import in.campus.desk.backend.common.responses.ProblemResponse;
import in.campus.desk.backend.module.auth.SessionCookies;
import in.campus.desk.backend.module.campus.dto.CampusReview.*;
import in.campus.desk.backend.module.campus.entity.CampusAccessRequest.Status;
import in.campus.desk.backend.module.campus.service.CampusReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping(value = "/api/platform/campus-access/requests", produces = MediaType.APPLICATION_JSON_VALUE)
@SecurityRequirement(name = SessionCookies.PLATFORM)
@Tag(name = "CampusReview", description = "Platform admin review of campus setup requests.")
@RequiredArgsConstructor
public class CampusReviewController {
    private final CampusReviewService review;

    @GetMapping
    @Operation(summary = "List campus setup requests by status")
    @ApiResponse(responseCode = "200", description = "Returns matching requests, most recently updated first.",
            useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequestProblem")
    public ReviewQueue listReviews(@RequestParam(required = false) @Nullable Status status) {
        return review.list(status);
    }

    @GetMapping("/{request}")
    @Operation(summary = "Review a campus setup request")
    @ApiResponse(responseCode = "200", description = "Returns the application, clarification history and decision.",
            useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "The campus request does not exist.",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class)))
    public ReviewDetail getReview(@PathVariable UUID request) {
        return review.detail(request);
    }

    @PostMapping(value = "/{request}/decision", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Approve, decline or request information")
    @ApiResponse(responseCode = "200", description = "Returns the new status and the workspace link on approval.",
            useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "The campus request does not exist.",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class)))
    @ApiResponse(responseCode = "409", description = "The request is no longer pending or the workspace already exists.",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class)))
    public DecisionResult decideReview(@AuthenticationPrincipal String email, @PathVariable UUID request,
                                       @Valid @RequestBody DecisionRequest input) {
        return review.decide(email, request, input);
    }
}
