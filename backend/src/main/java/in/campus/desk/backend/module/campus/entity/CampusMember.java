package in.campus.desk.backend.module.campus.entity;

import in.campus.desk.backend.module.auth.Account;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Table(
        name = "campus_members",
        uniqueConstraints = {
                @UniqueConstraint(columnNames = {"campus_id", "account_id"}),
                @UniqueConstraint(name = "uq_member_campus", columnNames = {"campus_id", "id"}),
                @UniqueConstraint(name = "uq_member_campus_role", columnNames = {"id", "campus_id", "role"})
        }
)
public class CampusMember {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "campus_id", nullable = false)
    private Campus campus;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private Role role = Role.STAFF;

    @Builder.Default
    @Column(nullable = false)
    private boolean active = true;

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;

    public enum Role {
        CAMPUS_ADMIN,
        STAFF,
        STUDENT
    }
}
