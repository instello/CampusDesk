package in.campus.desk.backend.module.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface PlatformAdminRepository extends JpaRepository<PlatformAdmin, String> {
    @Transactional
    @Modifying
    @Query(value = """
            INSERT INTO platform_admins (email, active, version)
            VALUES (:email, true, 0)
            ON CONFLICT (email) DO NOTHING
            """, nativeQuery = true)
    void provision(String email);
}
