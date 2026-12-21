package in.campus.desk.backend.module.ticket;

import in.campus.desk.backend.module.campus.entity.CampusMember;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ticket_upvotes")
class TicketUpvote {
    @Embeddable
    record Key(@Column(name = "ticket_id") UUID ticketId, @Column(name = "voter_member_id") UUID voterMemberId) {}

    @EmbeddedId Key id;
    @Column(name = "campus_id", nullable = false) UUID campusId;
    @Column(nullable = false) Instant createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campus_id", referencedColumnName = "campus_id", insertable = false, updatable = false)
    @JoinColumn(name = "ticket_id", referencedColumnName = "id", insertable = false, updatable = false)
    Ticket ticket;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campus_id", referencedColumnName = "campus_id", insertable = false, updatable = false)
    @JoinColumn(name = "voter_member_id", referencedColumnName = "id", insertable = false, updatable = false)
    CampusMember voter;
}
