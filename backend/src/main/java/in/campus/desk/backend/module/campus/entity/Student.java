package in.campus.desk.backend.module.campus.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "students", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"campus_id", "normalized_usn"}),
        @UniqueConstraint(columnNames = "member_id")
})
public class Student {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumns(value = {
            @JoinColumn(name = "member_id", referencedColumnName = "id", nullable = false),
            @JoinColumn(name = "campus_id", referencedColumnName = "campus_id", nullable = false),
            @JoinColumn(name = "member_role", referencedColumnName = "role", nullable = false,
                    columnDefinition = "varchar(255) default 'STUDENT' check (member_role = 'STUDENT')")
    }, foreignKey = @ForeignKey(name = "fk_student_membership"))
    private CampusMember member;

    @Column(nullable = false)
    private String fullName;

    @Column(nullable = false)
    private String usn;

    @Column(nullable = false, columnDefinition = "text")
    private String normalizedUsn;

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;
}
