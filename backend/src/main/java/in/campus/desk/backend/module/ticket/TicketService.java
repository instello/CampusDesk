package in.campus.desk.backend.module.ticket;

import in.campus.desk.backend.common.exceptions.ApiProblemException;
import in.campus.desk.backend.common.responses.ProblemCode;
import in.campus.desk.backend.module.campus.entity.Campus;
import in.campus.desk.backend.module.campus.entity.CampusMember.Role;
import in.campus.desk.backend.module.campus.repository.CampusRepository;
import in.campus.desk.backend.module.ticket.TicketRepository.Viewer;
import in.campus.desk.backend.module.ticket.Tickets.*;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

import static in.campus.desk.backend.module.campus.entity.CampusMember.Role.*;

@Service
@RequiredArgsConstructor
@Transactional
public class TicketService {
    private final TicketRepository tickets;
    private final CampusRepository campuses;
    private final TicketCursor cursors;
    private final ApplicationEventPublisher events;

    public TicketItem submit(String email, String campus, SubmitTicket input) {
        var student = requireWriter(email, campus, STUDENT);
        var id = UUID.randomUUID();
        var reference = "CD-" + id.toString().replace("-", "").substring(0, 12);
        var ticket = tickets.insertOpen(student, id, reference, input);
        events.publishEvent(new TicketEvents.Changed(student.campus()));
        return ticket;
    }

    public TicketDetail resolve(String email, String campus, UUID id, String summary) {
        var admin = requireWriter(email, campus, CAMPUS_ADMIN);
        if (!tickets.resolveIfOpen(admin, id, summary)) {
            // A missing or out-of-campus ticket is a 404. An existing closed ticket is a 409.
            requireTicket(admin, id);
            throw new ApiProblemException(HttpStatus.CONFLICT, ProblemCode.CONFLICT, "This ticket was already resolved.");
        }
        events.publishEvent(new TicketEvents.Changed(admin.campus()));
        return tickets.detail(admin, id).orElseThrow(TicketService::missing);
    }

    @Transactional(readOnly = true)
    public TicketDetail detail(String email, String campus, UUID id) {
        var viewer = requireReader(email, campus);
        return tickets.detail(viewer, id).orElseThrow(TicketService::missing);
    }

    @Transactional(readOnly = true)
    public TicketPage list(String email, String campus, @Nullable TicketStatus status, TicketView view,
                           @Nullable String cursor, int limit) {
        var viewer = requireReader(email, campus);
        if (view == TicketView.MINE && viewer.role() != STUDENT) {
            throw new ApiProblemException(HttpStatus.BAD_REQUEST, ProblemCode.BAD_REQUEST, "Only students can filter by MINE.");
        }
        String scope = viewer.campus() + ":" + viewer.member() + ":" + status + ":" + view;
        UUID after = cursor == null ? null : cursors.decode(cursor, scope);
        // The extra row tells us whether the client can request another page.
        var rows = tickets.list(viewer, status, view, after, limit + 1);
        if (rows.size() <= limit) return new TicketPage(rows, null);
        return new TicketPage(rows.subList(0, limit), cursors.encode(rows.get(limit - 1).id(), scope));
    }

    public VoteState vote(String email, String campus, UUID id, boolean upvoted) {
        var student = requireWriter(email, campus, STUDENT);
        requireTicket(student, id);
        return tickets.setVote(student, id, upvoted);
    }

    @Transactional(readOnly = true)
    public UUID feedCampus(String email, String campus) {
        return requireReader(email, campus).campus();
    }

    private Viewer requireReader(String email, String campus) {
        return tickets.findActiveMember(campusId(campus), email, false)
                .filter(viewer -> viewer.role() == STUDENT || viewer.role() == CAMPUS_ADMIN)
                .orElseThrow(TicketService::forbidden);
    }

    private Viewer requireWriter(String email, String campus, Role required) {
        return tickets.findActiveMember(campusId(campus), email, true)
                .filter(viewer -> viewer.role() == required)
                .orElseThrow(TicketService::forbidden);
    }

    private UUID campusId(String key) {
        Optional<Campus> found;
        try {
            found = campuses.findById(UUID.fromString(key));
        } catch (IllegalArgumentException notId) {
            found = campuses.findBySlug(key);
        }
        return found.orElseThrow(TicketService::missing).getId();
    }

    private void requireTicket(Viewer viewer, UUID id) {
        if (!tickets.exists(viewer.campus(), id)) throw missing();
    }

    private static ApiProblemException forbidden() {
        return new ApiProblemException(HttpStatus.FORBIDDEN, ProblemCode.FORBIDDEN,
                "You do not have permission to perform this ticket action.");
    }

    private static ApiProblemException missing() {
        return new ApiProblemException(HttpStatus.NOT_FOUND, ProblemCode.RESOURCE_NOT_FOUND, "Campus or ticket not found.");
    }
}
