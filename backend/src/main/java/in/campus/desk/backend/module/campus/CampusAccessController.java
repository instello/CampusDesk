package in.campus.desk.backend.module.campus;

import in.campus.desk.backend.common.responses.ProblemResponse;
import in.campus.desk.backend.module.auth.SessionCookies;
import in.campus.desk.backend.module.campus.dto.CampusAccessRequestList;
import in.campus.desk.backend.module.campus.dto.CampusAccessRequestResponse;
import in.campus.desk.backend.module.campus.dto.ClarificationReplyRequest;
import in.campus.desk.backend.module.campus.dto.SubmitCampusAccessRequest;
import in.campus.desk.backend.module.campus.service.CampusAccessService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/campus-access")
@Tag(name = "CampusAccess", description = "Campus setup requests for the verified representative.")
@SecurityRequirement(name = SessionCookies.CAMPUS_SETUP)
@RequiredArgsConstructor
public class CampusAccessController {
    private final CampusAccessService access;

    @Operation(summary = "List my campus access requests")
    @ApiResponse(responseCode = "200",
            description = "Returns an empty list or the signed-in representative’s request with its current status.",
            useReturnTypeSchema = true)
    @GetMapping(path = "/requests", produces = MediaType.APPLICATION_JSON_VALUE)
    public CampusAccessRequestList listMyRequests(@AuthenticationPrincipal String email) {
        return access.listMyRequests(email);
    }

    @Operation(summary = "Submit a campus access request",
            description = "Creates one request per verified setup email. Valid retries return the original request unchanged.")
    @ApiResponse(responseCode = "201",
            description = "The request was submitted for review. Returns its ID and pending status.",
            useReturnTypeSchema = true)
    @ApiResponse(responseCode = "200",
            description = "Returns the existing request ID and current status without changing the submission.",
            useReturnTypeSchema = true)
    @PostMapping(path = "/requests", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CampusAccessRequestResponse> submit(
            @AuthenticationPrincipal String email, @Valid @RequestBody SubmitCampusAccessRequest input) {
        var submission = access.submit(email, input);
        return ResponseEntity.status(submission.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(new CampusAccessRequestResponse(submission.id(), submission.status()));
    }

    @Operation(summary = "Reply to a campus access clarification",
            description = "Answers the open question on the signed-in representative’s request and returns it to review.")
    @ApiResponse(responseCode = "200",
            description = "The reply was saved. Returns the request ID and PENDING_REVIEW status.",
            useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404",
            description = "The request does not exist or belongs to another representative.",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemResponse.class)))
    @ApiResponse(responseCode = "409",
            description = "The request is not awaiting a reply or the clarification has already been answered.",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemResponse.class)))
    @PostMapping(path = "/requests/{request}/reply", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public CampusAccessRequestResponse replyToClarification(
            @AuthenticationPrincipal String email, @PathVariable("request") UUID requestId,
            @Valid @RequestBody ClarificationReplyRequest input) {
        return access.replyToClarification(email, requestId, input.reply());
    }
}
