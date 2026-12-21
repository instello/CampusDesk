package in.campus.desk.backend.module.auth;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface AccountRepository extends JpaRepository<Account, UUID> {
  Optional<Account> findByEmailAddressAndEmailVerifiedAtIsNotNull(String emailAddress);

  Optional<Account> findByEmailAddress(String email);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<Account> findLockedByEmailAddressAndEmailVerifiedAtIsNotNull(String emailAddress);

  @Modifying
  @Query(
      value =
          """
            INSERT INTO accounts (id, email_address, created_at, updated_at, active, version)
            VALUES (gen_random_uuid(), :email, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, true, 0)
            ON CONFLICT (email_address) DO NOTHING
            """,
      nativeQuery = true)
  void ensureAccount(String email);

  @Transactional
  @Modifying
  @Query(
      value =
          """
            INSERT INTO accounts (id, email_address, email_verified_at, created_at, updated_at, active, version)
            VALUES (gen_random_uuid(), :email, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, true, 0)
            ON CONFLICT (email_address) DO UPDATE
            SET email_verified_at = EXCLUDED.email_verified_at
            WHERE accounts.email_verified_at IS NULL AND accounts.active
            """,
      nativeQuery = true)
  void verifyEmail(String email);
}
