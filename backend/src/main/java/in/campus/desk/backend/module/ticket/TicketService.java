package in.campus.desk.backend.module.ticket;

import in.campus.desk.backend.common.exceptions.ApiProblemException;
import in.campus.desk.backend.common.responses.ProblemCode;
import in.campus.desk.backend.module.campus.entity.Campus;
import in.campus.desk.backend.module.campus.entity.CampusMember.Role;
import in.campus.desk.backend.module.campus.repository.CampusRepository;
import in.campus.desk.backend.module.ticket.Tickets.*;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

import static in.campus.desk.backend.module.campus.entity.CampusMember.Role.*;

@Service
@RequiredArgsConstructor
@Transactional
public class TicketService {
    private final JdbcClient db;
    private final CampusRepository campuses;
    private final TicketCursor cursors;
    private final ApplicationEventPublisher events;

    @Transactional(readOnly = true)
    public UUID feedCampus(String email, String campus) {
        return viewer(email, campus, null).campus;
    }

    private record Viewer(UUID campus, UUID member, Role role) {}

    private Viewer viewer(String email, String key, @Nullable Role required) {
        Optional<Campus> found;
        try {
            found = campuses.findById(UUID.fromString(key));
        } catch (IllegalArgumentException notId) {
            found = campuses.findBySlug(key);
        }
        UUID campus = found.orElseThrow(TicketService::missing).getId();
        // Hold a shared membership lock through writes so deactivation cannot race the permission check.
        String query = """
                select m.id, m.role from campus_members m join accounts a on a.id = m.account_id
                where m.campus_id = ? and m.active and a.active and a.email_address = ?
                """;
        return db.sql(required == null ? query : query + " for share of m")
                .params(campus, email)
                .query((r, n) -> new Viewer(campus, r.getObject("id", UUID.class), Role.valueOf(r.getString("role"))))
                .optional().filter(v -> required == null ? v.role == STUDENT || v.role == CAMPUS_ADMIN : v.role == required)
                .orElseThrow(() -> new ApiProblemException(HttpStatus.FORBIDDEN, ProblemCode.FORBIDDEN,
                        "You do not have permission to perform this ticket action."));
    }

    private static ApiProblemException missing() {
        return new ApiProblemException(HttpStatus.NOT_FOUND, ProblemCode.RESOURCE_NOT_FOUND, "Campus or ticket not found.");
    }

    public TicketItem submit(String email, String campus, SubmitTicket input) {
        var v = viewer(email, campus, STUDENT);
        var id = UUID.randomUUID();
        var ticket = db.sql("""
                insert into tickets (id, campus_id, requester_member_id, reference, subject, description, status,
                                     created_at, updated_at)
                values (?, ?, ?, ?, ?, ?, 'OPEN', now(), now())
                returning *, 0 as votes, false as voted
                """).params(id, v.campus, v.member, "CD-" + id.toString().replace("-", "").substring(0, 12),
                input.subject().strip(), input.description().strip()).query(TicketService::item).single();
        events.publishEvent(new TicketEvents.Changed(v.campus));
        return ticket;
    }

    private static final String VOTES = """
            (select count(*) from ticket_upvotes u where u.ticket_id = t.id) as votes,
            (:student and exists(select 1 from ticket_upvotes u
                                  where u.ticket_id = t.id and u.voter_member_id = :member)) as voted
            """;

    private static TicketItem item(ResultSet r, int row) throws SQLException {
        return new TicketItem(r.getObject("id", UUID.class), r.getString("reference"), r.getString("subject"),
                TicketStatus.valueOf(r.getString("status")), r.getTimestamp("updated_at").toInstant(),
                r.getLong("votes"), r.getBoolean("voted"));
    }

    private JdbcClient.StatementSpec query(String sql, Viewer v) {
        return db.sql(sql).param("campus", v.campus).param("member", v.member).param("student", v.role == STUDENT);
    }

    @Transactional(readOnly = true)
    public TicketPage list(String email, String campus, @Nullable TicketStatus status, TicketView view,
                           @Nullable String cursor, int limit) {
        var v = viewer(email, campus, null);
        if (view == TicketView.MINE && v.role != STUDENT) {
            throw new ApiProblemException(HttpStatus.BAD_REQUEST, ProblemCode.BAD_REQUEST, "Only students can filter by MINE.");
        }
        String scope = v.campus + ":" + v.member + ":" + status + ":" + view;
        String sql = "select t.id, t.reference, t.subject, t.status, t.updated_at, " + VOTES
                + " from tickets t where t.campus_id = :campus"
                + (status == null ? "" : " and t.status = :status")
                + (view == TicketView.MINE ? " and t.requester_member_id = :member" : "")
                + (cursor == null ? "" : " and (t.created_at, t.id) < "
                    + "(select created_at, id from tickets where campus_id = :campus and id = :after)")
                + " order by t.created_at desc, t.id desc limit :size";
        var statement = query(sql, v).param("size", limit + 1);
        if (status != null) statement.param("status", status.name());
        if (cursor != null) statement.param("after", cursors.decode(cursor, scope));
        var rows = statement.query(TicketService::item).list();
        if (rows.size() <= limit) return new TicketPage(rows, null);
        return new TicketPage(rows.subList(0, limit), cursors.encode(rows.get(limit - 1).id(), scope));
    }

    @Transactional(readOnly = true)
    public TicketDetail detail(String email, String campus, UUID id) {
        return detail(viewer(email, campus, null), id);
    }

    private TicketDetail detail(Viewer v, UUID id) {
        return query("select t.*, r.full_name, " + VOTES + """
                from tickets t
                left join campus_members m on m.id = t.resolved_by_member_id
                left join campus_access_requests r on r.approved_campus_id = t.campus_id and r.requester_id = m.account_id
                where t.campus_id = :campus and t.id = :id
                """, v).param("id", id).query((r, n) -> {
            var row = item(r, n);
            String name = r.getString("full_name");
            var resolution = row.status() == TicketStatus.OPEN ? null : new Resolution(r.getString("resolution_summary"),
                    new Resolver(name == null ? "Campus Admin" : name, CAMPUS_ADMIN.name()),
                    r.getTimestamp("resolved_at").toInstant());
            return new TicketDetail(id, row.reference(), row.subject(), row.status(), row.updatedAt(),
                    row.upvoteCount(), row.upvotedByCurrentUser(), r.getString("description"), resolution);
        }).optional().orElseThrow(TicketService::missing);
    }

    private void requireTicket(Viewer v, UUID id) {
        if (db.sql("select id from tickets where campus_id = ? and id = ?")
                .params(v.campus, id).query(UUID.class).optional().isEmpty()) throw missing();
    }

    public VoteState vote(String email, String campus, UUID id, boolean upvoted) {
        var v = viewer(email, campus, STUDENT);
        requireTicket(v, id);
        if (upvoted) {
            db.sql("""
                    insert into ticket_upvotes (campus_id, ticket_id, voter_member_id, created_at)
                    values (?, ?, ?, now()) on conflict (ticket_id, voter_member_id) do nothing
                    """).params(v.campus, id, v.member).update();
        } else {
            db.sql("delete from ticket_upvotes where campus_id = ? and ticket_id = ? and voter_member_id = ?")
                    .params(v.campus, id, v.member).update();
        }
        return query("select " + VOTES + " from tickets t where t.campus_id = :campus and t.id = :id", v)
                .param("id", id).query((r, n) -> new VoteState(r.getLong("votes"), r.getBoolean("voted"))).single();
    }

    public TicketDetail resolve(String email, String campus, UUID id, String summary) {
        var v = viewer(email, campus, CAMPUS_ADMIN);
        int updated = db.sql("""
                update tickets set status = 'RESOLVED', resolution_summary = ?, resolved_by_member_id = ?,
                                   resolved_at = now(), updated_at = now()
                where campus_id = ? and id = ? and status = 'OPEN'
                """).params(summary.strip(), v.member, v.campus, id).update();
        if (updated == 0) {
            requireTicket(v, id);
            throw new ApiProblemException(HttpStatus.CONFLICT, ProblemCode.CONFLICT, "This ticket was already resolved.");
        }
        events.publishEvent(new TicketEvents.Changed(v.campus));
        return detail(v, id);
    }
}
