package in.campus.desk.backend.module.campus.repository;

import in.campus.desk.backend.module.campus.entity.Student;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

public interface StudentRepository extends JpaRepository<Student, UUID> {
    @EntityGraph(attributePaths = {"member", "member.account"})
    @Query("""
            select s from Student s where s.member.campus.id = :campus
            and (:active is null or s.member.active = :active)
            order by s.createdAt desc, s.id desc
            """)
    Page<Student> list(UUID campus, @Nullable Boolean active, Pageable pageable);

    Optional<Student> findByIdAndMemberCampusId(UUID id, UUID campus);
}
