package in.campus.desk.backend.module.platformAuth;

import in.campus.desk.backend.testcontainers.PostgresTestConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Import(PostgresTestConfiguration.class)
class PlatformAdminRepositoryTest {
    private static final String EMAIL = "admin@example.edu";

    private final PlatformAdminRepository admins;
    private final TestEntityManager entityManager;

    @Autowired
    PlatformAdminRepositoryTest(PlatformAdminRepository admins, TestEntityManager entityManager) {
        this.admins = admins;
        this.entityManager = entityManager;
    }

    @Test
    void provisioningSameEmailTwiceCreatesOnlyOneActiveAdmin() {
        admins.provision(EMAIL);
        admins.provision(EMAIL);

        assertThat(admins.findAll()).singleElement().satisfies(admin -> {
            assertThat(admin.getEmail()).isEqualTo(EMAIL);
            assertThat(admin.isActive()).isTrue();
            assertThat(admin.getVersion()).isZero();
        });
    }

    @Test
    void provisioningDoesNotReEnableDisabledAdminOrResetAccessVersion() {
        admins.provision(EMAIL);
        PlatformAdmin admin = admins.findById(EMAIL).orElseThrow();
        admin.setActive(false);
        admins.flush();
        long disabledVersion = admin.getVersion();
        assertThat(disabledVersion).isPositive();

        admins.provision(EMAIL);
        entityManager.clear();

        assertThat(admins.findAll()).singleElement().satisfies(savedAdmin -> {
            assertThat(savedAdmin.getEmail()).isEqualTo(EMAIL);
            assertThat(savedAdmin.isActive()).isFalse();
            assertThat(savedAdmin.getVersion()).isEqualTo(disabledVersion);
        });
    }
}
