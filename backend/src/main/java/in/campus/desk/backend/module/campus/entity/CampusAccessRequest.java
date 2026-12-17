package in.campus.desk.backend.module.campus.entity;

import in.campus.desk.backend.module.platformAuth.PlatformAdmin;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
@Table(name = "campus_access_requests")
public class CampusAccessRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String emailAddress;

    @Column(nullable = false)
    private String proposedCampusName;

    @Column(nullable = false)
    private String fullName;

    @Column(nullable = false)
    private String jobTitle;

    @Column(nullable = false)
    private String officialWebsite;

    @Column(nullable = false)
    private  String location;

    @Column(nullable = false)
    private String campusKey;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private Status status = Status.PENDING_REVIEW;

    private String rejectedReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approver_id")
    private PlatformAdmin approver;

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private  Instant updatedAt;

    enum Status {
        PENDING_REVIEW,
        APPROVED,
        CLARIFICATION_REQUIRED,
        REJECTED
    }

}
