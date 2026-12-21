package in.campus.desk.backend.module.ticket;

import in.campus.desk.backend.module.campus.entity.Campus;
import in.campus.desk.backend.module.campus.entity.CampusMember;
import jakarta.persistence.*;
import org.hibernate.annotations.Check;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tickets", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"campus_id", "reference"}),
        @UniqueConstraint(columnNames = {"campus_id", "id"})
}, indexes = {
        @Index(name = "ticket_feed", columnList = "campus_id, created_at DESC, id DESC"),
        @Index(name = "ticket_status_feed", columnList = "campus_id, status, created_at DESC, id DESC"),
        @Index(name = "ticket_requester_feed", columnList = "campus_id, requester_member_id, created_at DESC, id DESC")
})
@Check(constraints = """
        subject ~ '[^[:space:]]' and description ~ '[^[:space:]]' and (
          (status = 'OPEN' and resolution_summary is null and resolved_at is null and resolved_by_member_id is null)
          or (status = 'RESOLVED' and resolution_summary is not null and resolution_summary ~ '[^[:space:]]'
              and resolved_at is not null and resolved_by_member_id is not null))
        """)
class Ticket {
    @Id UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "campus_id", nullable = false)
    Campus campus;

    @Column(name = "requester_member_id", nullable = false)
    UUID requesterMemberId;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campus_id", referencedColumnName = "campus_id", insertable = false, updatable = false)
    @JoinColumn(name = "requester_member_id", referencedColumnName = "id", insertable = false, updatable = false)
    CampusMember requester;

    @Column(nullable = false) String reference;
    @Column(nullable = false, columnDefinition = "text") String subject;
    @Column(nullable = false, columnDefinition = "text") String description;
    @Enumerated(EnumType.STRING) @Column(nullable = false) Tickets.TicketStatus status;
    @Column(nullable = false) Instant createdAt;
    @Column(nullable = false) Instant updatedAt;

    @Column(columnDefinition = "text") String resolutionSummary;
    Instant resolvedAt;
    @Column(name = "resolved_by_member_id") UUID resolvedByMemberId;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campus_id", referencedColumnName = "campus_id", insertable = false, updatable = false)
    @JoinColumn(name = "resolved_by_member_id", referencedColumnName = "id", insertable = false, updatable = false)
    CampusMember resolver;
}
