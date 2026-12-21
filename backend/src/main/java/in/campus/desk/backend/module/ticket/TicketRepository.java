package in.campus.desk.backend.module.ticket;

import in.campus.desk.backend.module.campus.entity.CampusMember.Role;
import in.campus.desk.backend.module.ticket.Tickets.*;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static in.campus.desk.backend.module.campus.entity.CampusMember.Role.CAMPUS_ADMIN;
import static in.campus.desk.backend.module.campus.entity.CampusMember.Role.STUDENT;

@Repository
@RequiredArgsConstructor
public class TicketRepository {
    private final JdbcClient db;

    // A membership identifies the same account differently in each campus.
    record Viewer(UUID campus, UUID member, Role role) {}

    Optional<Viewer> findActiveMember(UUID campus, String email, boolean lockForWrite) {
        // Hold a shared membership lock through writes so deactivation cannot race the permission check.
        String query = """
                select m.id, m.role from campus_members m join accounts a on a.id = m.account_id
                where m.campus_id = ? and m.active and a.active and a.email_address = ?
                """;
        return db.sql(lockForWrite ? query + " for share of m" : query)
                .params(campus, email)
                .query((r, n) -> new Viewer(campus, r.getObject("id", UUID.class), Role.valueOf(r.getString("role"))))
                .optional();
    }

    TicketItem insertOpen(Viewer student, UUID id, String reference, SubmitTicket input) {
        return db.sql("""
                insert into tickets (id, campus_id, requester_member_id, reference, subject, description, status,
                                     created_at, updated_at)
                values (:id, :campus, :student, :reference, :subject, :description, 'OPEN', now(), now())
                returning *, 0 as votes, false as voted
                """)
                .param("id", id)
                .param("campus", student.campus())
                .param("student", student.member())
                .param("reference", reference)
                .param("subject", input.subject().strip())
                .param("description", input.description().strip())
                .query(TicketRepository::item).single();
    }

    boolean resolveIfOpen(Viewer admin, UUID id, String summary) {
        // Checking OPEN in the UPDATE lets only one concurrent resolution win.
        int updated = db.sql("""
                update tickets
                set status = 'RESOLVED', resolution_summary = :summary, resolved_by_member_id = :admin,
                    resolved_at = now(), updated_at = now()
                where campus_id = :campus and id = :id and status = 'OPEN'
                """)
                .param("summary", summary.strip())
                .param("admin", admin.member())
                .param("campus", admin.campus())
                .param("id", id)
                .update();
        return updated == 1;
    }

    boolean exists(UUID campus, UUID id) {
        return db.sql("select id from tickets where campus_id = ? and id = ?")
                .params(campus, id).query(UUID.class).optional().isPresent();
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

    private JdbcClient.StatementSpec query(String sql, Viewer viewer) {
        return db.sql(sql)
                .param("campus", viewer.campus())
                .param("member", viewer.member())
                .param("student", viewer.role() == STUDENT);
    }

    List<TicketItem> list(Viewer viewer, @Nullable TicketStatus status, TicketView view,
                          @Nullable UUID after, int size) {
        String sql = "select t.id, t.reference, t.subject, t.status, t.updated_at, " + VOTES
                + " from tickets t where t.campus_id = :campus"
                + (status == null ? "" : " and t.status = :status")
                + (view == TicketView.MINE ? " and t.requester_member_id = :member" : "")
                + (after == null ? "" : " and (t.created_at, t.id) < "
                    + "(select created_at, id from tickets where campus_id = :campus and id = :after)")
                + " order by t.created_at desc, t.id desc limit :size";
        var statement = query(sql, viewer).param("size", size);
        if (status != null) statement.param("status", status.name());
        if (after != null) statement.param("after", after);
        return statement.query(TicketRepository::item).list();
    }

    Optional<TicketDetail> detail(Viewer viewer, UUID id) {
        return query("select t.*, r.full_name, " + VOTES + """
                from tickets t
                left join campus_members m on m.id = t.resolved_by_member_id
                left join campus_access_requests r on r.approved_campus_id = t.campus_id and r.requester_id = m.account_id
                where t.campus_id = :campus and t.id = :id
                """, viewer).param("id", id).query(TicketRepository::mapDetail).optional();
    }

    private static TicketDetail mapDetail(ResultSet result, int rowNumber) throws SQLException {
        var ticket = item(result, rowNumber);
        Resolution resolution = null;
        if (ticket.status() == TicketStatus.RESOLVED) {
            String name = result.getString("full_name");
            var admin = new Resolver(name == null ? "Campus Admin" : name, CAMPUS_ADMIN.name());
            resolution = new Resolution(result.getString("resolution_summary"), admin,
                    result.getTimestamp("resolved_at").toInstant());
        }
        return new TicketDetail(ticket.id(), ticket.reference(), ticket.subject(), ticket.status(), ticket.updatedAt(),
                ticket.upvoteCount(), ticket.upvotedByCurrentUser(), result.getString("description"), resolution);
    }

    VoteState setVote(Viewer viewer, UUID id, boolean upvoted) {
        if (upvoted) {
            db.sql("""
                    insert into ticket_upvotes (campus_id, ticket_id, voter_member_id, created_at)
                    values (?, ?, ?, now()) on conflict (ticket_id, voter_member_id) do nothing
                    """).params(viewer.campus(), id, viewer.member()).update();
        } else {
            db.sql("delete from ticket_upvotes where campus_id = ? and ticket_id = ? and voter_member_id = ?")
                    .params(viewer.campus(), id, viewer.member()).update();
        }
        return query("select " + VOTES + " from tickets t where t.campus_id = :campus and t.id = :id", viewer)
                .param("id", id).query((r, n) -> new VoteState(r.getLong("votes"), r.getBoolean("voted"))).single();
    }
}
