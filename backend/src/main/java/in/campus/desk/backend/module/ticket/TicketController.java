package in.campus.desk.backend.module.ticket;

import in.campus.desk.backend.module.auth.SessionCookies;
import in.campus.desk.backend.module.ticket.Tickets.*;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/campuses/{campus}/tickets")
@SecurityRequirement(name = SessionCookies.SESSION)
@ApiResponse(responseCode = "403", ref = "#/components/responses/ForbiddenProblem")
@ApiResponse(responseCode = "404", ref = "#/components/responses/GeneralProblem")
public class TicketController {
    private final TicketService service;
    private final TicketEvents events;

    @GetMapping(path = "/events", produces = "text/event-stream")
    @ApiResponse(responseCode = "200", description = "Refresh the campus feed after a submission or resolution.",
            content = @Content(mediaType = "text/event-stream", schema = @Schema(type = "string")))
    public ResponseEntity<SseEmitter> ticketEvents(@AuthenticationPrincipal String email,
                                                    @PathVariable String campus) throws IOException {
        // Compression can buffer small events until the stream closes.
        return ResponseEntity.ok().header("Cache-Control", "no-store, no-transform")
                .header("X-Accel-Buffering", "no")
                .body(events.subscribe(service.feedCampus(email, campus)));
    }

    @PostMapping(consumes = "application/json")
    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(responseCode = "201", description = "New open ticket.", useReturnTypeSchema = true)
    public TicketItem submitTicket(@AuthenticationPrincipal String email, @PathVariable String campus,
                                   @Valid @RequestBody SubmitTicket input) {
        return service.submit(email, campus, input);
    }

    @GetMapping
    @ApiResponse(responseCode = "200", description = "Newest campus tickets first.", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequestProblem")
    public TicketPage listTickets(@AuthenticationPrincipal String email, @PathVariable String campus,
                                  @RequestParam(required = false) TicketStatus status,
                                  @RequestParam(defaultValue = "ALL") TicketView view,
                                  @RequestParam(required = false) String cursor,
                                  @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        return service.list(email, campus, status, view, cursor, limit);
    }

    @GetMapping("/{ticket}")
    @ApiResponse(responseCode = "200", description = "Ticket details and outcome.", useReturnTypeSchema = true)
    public TicketDetail getTicket(@AuthenticationPrincipal String email, @PathVariable String campus,
                                  @PathVariable UUID ticket) {
        return service.detail(email, campus, ticket);
    }

    @PutMapping(path = "/{ticket}/upvote", consumes = "application/json")
    @ApiResponse(responseCode = "200", description = "Current upvote state.", useReturnTypeSchema = true)
    public VoteState setTicketUpvote(@AuthenticationPrincipal String email, @PathVariable String campus,
                                    @PathVariable UUID ticket, @Valid @RequestBody SetUpvote input) {
        return service.vote(email, campus, ticket, input.upvoted());
    }

    @PostMapping(path = "/{ticket}/resolve", consumes = "application/json")
    @ApiResponse(responseCode = "200", description = "Resolved ticket.", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "409", ref = "#/components/responses/GeneralProblem")
    public TicketDetail resolveTicket(@AuthenticationPrincipal String email, @PathVariable String campus,
                                      @PathVariable UUID ticket, @Valid @RequestBody ResolveTicket input) {
        return service.resolve(email, campus, ticket, input.summary());
    }
}
