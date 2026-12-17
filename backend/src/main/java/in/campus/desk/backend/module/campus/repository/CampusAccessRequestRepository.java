package in.campus.desk.backend.module.campus.repository;

import in.campus.desk.backend.module.campus.entity.CampusAccessRequest;
import in.campus.desk.backend.module.campus.entity.CampusAccount;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CampusAccessRequestRepository extends JpaRepository<CampusAccessRequest, UUID> {
    List<CampusAccessRequest> findAllByOrderByUpdatedAtDesc();
    List<CampusAccessRequest> findByStatusOrderByUpdatedAtDesc(CampusAccessRequest.Status status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<CampusAccessRequest> findLockedById(UUID id);

    Optional<CampusAccessRequest> findByRequesterAndEmailAddress(CampusAccount requester, String emailAddress);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<CampusAccessRequest> findLockedByIdAndRequesterAndEmailAddress(
            UUID id, CampusAccount requester, String emailAddress);

    Optional<CampusAccessRequest> findByEmailAddress(String emailAddress);
}
