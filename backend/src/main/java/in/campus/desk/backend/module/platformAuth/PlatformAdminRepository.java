package in.campus.desk.backend.module.platformAuth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface PlatformAdminRepository extends JpaRepository<PlatformAdmin, String> {
    /**
     * Creates an active platform admin if the email address is new.
     * Repeated calls leave the existing account unchanged, even if it is disabled.
     * @param email the platform admin’s email address.
     */
    @Transactional
    @Modifying
    @Query(value = """
            INSERT INTO platform_admins (email, active, version)
            VALUES (:email, true, 0)
            ON CONFLICT (email) DO NOTHING
            """, nativeQuery = true)
    void provision(String email);
}
