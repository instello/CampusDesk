package in.campus.desk.backend.module.campus.repository;

import in.campus.desk.backend.module.campus.entity.CampusAccount;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

public interface CampusAccountRepository extends JpaRepository<CampusAccount, UUID> {
    Optional<CampusAccount> findByEmailAddressAndEmailVerifiedAtIsNotNull(String emailAddress);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<CampusAccount> findLockedByEmailAddressAndEmailVerifiedAtIsNotNull(String emailAddress);

    @Transactional
    @Modifying
    @Query(value = """
            INSERT INTO campus_accounts (id, email_address, email_verified_at, created_at)
            VALUES (gen_random_uuid(), :email, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
            ON CONFLICT (email_address) DO UPDATE
            SET email_verified_at = EXCLUDED.email_verified_at
            WHERE campus_accounts.email_verified_at IS NULL
            """, nativeQuery = true)
    void verifyEmail(String email);
}
