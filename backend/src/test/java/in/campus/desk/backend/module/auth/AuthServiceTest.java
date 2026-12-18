package in.campus.desk.backend.module.auth;

import in.campus.desk.backend.module.campus.repository.CampusMemberRepository;
import in.campus.desk.backend.module.platformAuth.PlatformAdminRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AuthServiceTest {
    private final AuthStore store = mock(AuthStore.class);
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final AuthService auth = new AuthService(accounts, mock(PlatformAdminRepository.class),
            mock(CampusMemberRepository.class), mock(AuthMailer.class), mock(OtpEncoder.class), store);

    @Test
    void checksCurrentAccountAndAccessVersionOnEachRequest() {
        var account = Account.builder().id(UUID.randomUUID()).emailAddress("user@example.edu")
                .emailVerifiedAt(Instant.now()).build();
        when(accounts.findById(account.getId())).thenReturn(Optional.of(account));
        when(store.findSession("token")).thenReturn(Optional.of(Map.of(
                "accountId", account.getId().toString(), "version", "0")));
        assertThat(auth.sessionEmail("token")).contains(account.getEmailAddress());
        account.setActive(false);
        assertThat(auth.sessionEmail("token")).isEmpty();
        account.setActive(true);
        account.setVersion(2);
        assertThat(auth.sessionEmail("token")).isEmpty();
    }

    @Test
    void anonymousRequestsSkipDatabaseLookups() {
        assertThat(auth.sessionEmail(null)).isEmpty();
        verifyNoInteractions(accounts);
    }
}
