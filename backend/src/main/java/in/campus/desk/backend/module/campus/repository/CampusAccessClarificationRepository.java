package in.campus.desk.backend.module.campus.repository;

import in.campus.desk.backend.module.campus.entity.CampusAccessClarification;
import in.campus.desk.backend.module.campus.entity.CampusAccessRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CampusAccessClarificationRepository extends JpaRepository<CampusAccessClarification, UUID> {
    Optional<CampusAccessClarification> findByRequestAndReplyIsNull(CampusAccessRequest request);
}
