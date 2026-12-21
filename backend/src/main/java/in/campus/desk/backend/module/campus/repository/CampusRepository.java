package in.campus.desk.backend.module.campus.repository;

import in.campus.desk.backend.module.campus.entity.Campus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CampusRepository extends JpaRepository<Campus, UUID> {
    Optional<Campus> findBySlug(String slug);
}
