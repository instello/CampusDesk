package in.campus.desk.backend.module.campus.entity;

import in.campus.desk.backend.module.platformAuth.PlatformAdmin;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "campus_access_clarifications")
public class CampusAccessClarification {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "request_id", nullable = false)
    private CampusAccessRequest request;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asked_by", nullable = false)
    private PlatformAdmin askedBy;

    @Column(nullable = false, columnDefinition = "text")
    private String question;

    @CreationTimestamp
    private Instant askedAt;

    @Column(columnDefinition = "text")
    private @Nullable String reply;

    private @Nullable Instant repliedAt;

    // PostgreSQL permits multiple NULLs in a unique column, so completed rounds keep their history.
    @Column(unique = true, insertable = false, updatable = false,
            columnDefinition = "uuid generated always as (case when reply is null then request_id end) stored")
    private @Nullable UUID openRequestId;
}
