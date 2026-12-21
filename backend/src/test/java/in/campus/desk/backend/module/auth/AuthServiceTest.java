package in.campus.desk.backend.module.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import in.campus.desk.backend.module.auth.dto.SessionResponse;
import in.campus.desk.backend.module.campus.entity.Campus;
import in.campus.desk.backend.module.campus.entity.CampusMember;
import in.campus.desk.backend.module.campus.repository.CampusMemberRepository;
import in.campus.desk.backend.module.platformAuth.PlatformAdminRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuthServiceTest {
  private final AuthStore store = mock(AuthStore.class);
  private final AccountRepository accounts = mock(AccountRepository.class);
  private final CampusMemberRepository members = mock(CampusMemberRepository.class);
  private final AuthService auth =
      new AuthService(
          accounts,
          mock(PlatformAdminRepository.class),
          members,
          mock(AuthMailer.class),
          mock(OtpEncoder.class),
          store);

  @Test
  void checksCurrentAccountAndAccessVersionOnEachRequest() {
    var account =
        Account.builder()
            .id(UUID.randomUUID())
            .emailAddress("user@example.edu")
            .emailVerifiedAt(Instant.now())
            .build();
    when(accounts.findById(account.getId())).thenReturn(Optional.of(account));
    when(store.findSession("token"))
        .thenReturn(Optional.of(Map.of("accountId", account.getId().toString(), "version", "0")));
    assertThat(auth.sessionEmail("token")).contains(account.getEmailAddress());
    account.setActive(false);
    assertThat(auth.sessionEmail("token")).isEmpty();
    account.setActive(true);
    account.setVersion(2);
    assertThat(auth.sessionEmail("token")).isEmpty();
  }

  @Test
  void sessionReflectsMembershipChangesWithoutAnotherCode() {
    String email = "student@example.edu";
    var account =
        Account.builder()
            .id(UUID.randomUUID())
            .emailAddress(email)
            .emailVerifiedAt(Instant.now())
            .build();
    var campus = Campus.builder().id(UUID.randomUUID()).name("East College").slug("east").build();
    var student =
        CampusMember.builder()
            .campus(campus)
            .account(account)
            .role(CampusMember.Role.STUDENT)
            .build();
    when(accounts.findByEmailAddressAndEmailVerifiedAtIsNotNull(email))
        .thenReturn(Optional.of(account));
    when(members.findByAccountIdAndActiveTrue(account.getId()))
        .thenReturn(List.of(student))
        .thenReturn(List.of());

    assertThat(auth.session(email).memberships())
        .containsExactly(
            new SessionResponse.Membership(
                campus.getId(), "East College", "east", CampusMember.Role.STUDENT));
    assertThat(auth.session(email).memberships()).isEmpty();
  }

  @Test
  void anonymousRequestsSkipDatabaseLookups() {
    assertThat(auth.sessionEmail(null)).isEmpty();
    verifyNoInteractions(accounts);
  }
}
