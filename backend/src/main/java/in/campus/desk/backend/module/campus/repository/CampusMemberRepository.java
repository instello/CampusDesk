package in.campus.desk.backend.module.campus.repository;

import in.campus.desk.backend.module.campus.entity.CampusMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CampusMemberRepository extends JpaRepository<CampusMember, UUID> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "campus")
    List<CampusMember> findByAccountIdAndActiveTrue(UUID accountId);
    Optional<CampusMember> findByCampusSlugAndAccountEmailAddressAndActiveTrue(String slug, String email);
    Optional<CampusMember> findByCampusIdAndAccountEmailAddressAndActiveTrue(UUID id, String email);
}
