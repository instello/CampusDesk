package in.campus.desk.backend.module.campus.repository;

import in.campus.desk.backend.module.campus.entity.CampusMember;
import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.UUID;
import java.util.Optional;

public interface CampusMemberRepository extends JpaRepository<CampusMember, UUID> {
    @Query("""
            select distinct account.emailVerifiedAt
            from CampusMember member join member.campusAccount account
            where account.emailAddress = :email and account.emailVerifiedAt is not null
            """)
    Optional<Instant> verifiedAtForMember(String email);

    Optional<CampusMember> findByCampusSlugAndCampusAccountEmailAddress(String slug, String email);
}
