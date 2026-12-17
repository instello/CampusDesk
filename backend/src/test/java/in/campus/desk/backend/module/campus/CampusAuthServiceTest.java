package in.campus.desk.backend.module.campus;

import in.campus.desk.backend.common.exceptions.ApiProblemException;
import in.campus.desk.backend.module.auth.AuthMailer;
import in.campus.desk.backend.module.campus.repository.CampusAccountRepository;
import in.campus.desk.backend.module.campus.service.CampusAuthService;
import in.campus.desk.backend.testcontainers.PostgresTestConfiguration;
import in.campus.desk.backend.testcontainers.RedisTestConfiguration;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=create-drop",
        "campusdesk.platform.otp-secret=test-only-secret-for-email-codes-12345"})
@Import({PostgresTestConfiguration.class, RedisTestConfiguration.class})
class CampusAuthServiceTest {
    private static final String EMAIL = "setup@example.edu";
    private static final String IP = "192.0.2.5";

    @Autowired CampusAuthService service;
    @Autowired CampusAccountRepository accounts;
    @MockitoBean AuthMailer mailer;

    @Test
    void verificationCreatesOneAccountAndRotatesTheSetupSession() {
        service.requestCode(" SETUP@example.edu ", IP);
        var codes = ArgumentCaptor.forClass(String.class);
        verify(mailer).sendOneTimeCodeEmail(eq(EMAIL), codes.capture());
        assertThatThrownBy(() -> service.verify(EMAIL, "invalid", IP, null))
                .isInstanceOf(ApiProblemException.class);
        assertThat(accounts.count()).isZero();

        String first = service.verify(EMAIL, codes.getValue(), IP, null);
        assertThat(service.sessionEmail(first)).contains(EMAIL);
        var account = accounts.findAll().getFirst();
        assertThat(account.getEmailAddress()).isEqualTo(EMAIL);
        assertThat(account.getEmailVerifiedAt()).isNotNull();

        service.requestCode(EMAIL, IP);
        verify(mailer, times(2)).sendOneTimeCodeEmail(eq(EMAIL), codes.capture());
        String second = service.verify(EMAIL, codes.getValue(), IP, first);
        assertThat(accounts.findAll()).singleElement().satisfies(saved ->
                assertThat(saved.getId()).isEqualTo(account.getId()));
        assertThat(service.sessionEmail(first)).isEmpty();
        assertThat(service.sessionEmail(second)).contains(EMAIL);
        service.signOut(second);
        assertThat(service.sessionEmail(second)).isEmpty();
    }
}
