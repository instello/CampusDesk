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
    default void provision(String email) {
        provisionAccount(email);
        grantAccess(email);
    }

    @Modifying
    @Query(value = """
            INSERT INTO accounts (id, email_address, created_at, updated_at, active, version)
            VALUES (gen_random_uuid(), :email, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, true, 0)
            ON CONFLICT (email_address) DO NOTHING
            """, nativeQuery = true)
    void provisionAccount(String email);

    @Modifying
    @Query(value = """
            INSERT INTO platform_admins (email, account_id, active, version)
            SELECT email_address, id, true, 0 FROM accounts WHERE email_address = :email
            ON CONFLICT (email) DO NOTHING
            """, nativeQuery = true)
    void grantAccess(String email);
}
