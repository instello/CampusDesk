package in.campus.desk.backend.module.platformAuth;

import static in.campus.desk.backend.module.auth.AuthScope.PLATFORM;
import in.campus.desk.backend.common.exceptions.ApiProblemException;
import in.campus.desk.backend.common.responses.ProblemCode;
import in.campus.desk.backend.module.auth.*;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.springframework.http.HttpStatus;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.matches;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class AuthServiceTest {
    private static final String EMAIL = "admin@example.edu";
    private static final String IP = "192.0.2.10";
    private static final String CODE = "012345";
    private static final String TOKEN = "a".repeat(43);
    private static final long ADMIN_VERSION = 3;

    private final PlatformAdminRepository admins = mock(PlatformAdminRepository.class);
    private final AuthStore store = mock(AuthStore.class);
    private final AuthMailer mailer = mock(AuthMailer.class);
    private final OtpEncoder encoder = mock(OtpEncoder.class);
    private final AuthService service = new AuthService(admins, new EmailAuthService(store, mailer, encoder));

    @Test
    void storesDigestBeforeEmailingCodeToActiveAdmin() {
        when(store.recordAttempt(PLATFORM, "request", EMAIL, IP, 3, 30)).thenReturn(true);
        when(admins.findById(EMAIL)).thenReturn(Optional.of(admin(true, ADMIN_VERSION)));
        when(encoder.encode(eq(PLATFORM), eq(EMAIL), eq(ADMIN_VERSION), matches("[0-9]{6}"))).thenReturn("digest");

        service.requestCode("  " + EMAIL.toUpperCase(Locale.ROOT) + "  ", IP);

        var calls = inOrder(store, mailer);
        calls.verify(store).recordAttempt(PLATFORM, "request", EMAIL, IP, 3, 30);
        calls.verify(store).saveCode(PLATFORM, EMAIL, "digest");
        calls.verify(mailer).sendOneTimeCodeEmail(eq(EMAIL), matches("[0-9]{6}"));
    }

    @Test
    void doesNotIssueCodeToUnknownEmail() {
        when(store.recordAttempt(PLATFORM, "request", EMAIL, IP, 3, 30)).thenReturn(true);
        when(admins.findById(EMAIL)).thenReturn(Optional.empty());

        service.requestCode(EMAIL, IP);

        verify(store, never()).saveCode(eq(PLATFORM), anyString(), anyString());
        verifyNoInteractions(mailer);
    }

    @Test
    void doesNotIssueCodeToDisabledAdmin() {
        when(store.recordAttempt(PLATFORM, "request", EMAIL, IP, 3, 30)).thenReturn(true);
        when(admins.findById(EMAIL)).thenReturn(Optional.of(admin(false, ADMIN_VERSION)));

        service.requestCode(EMAIL, IP);

        verify(store, never()).saveCode(eq(PLATFORM), anyString(), anyString());
        verifyNoInteractions(mailer);
    }

    @Test
    void rateLimitedCodeRequestStopsBeforeAdminLookupOrDelivery() {
        assertThatExceptionOfType(ApiProblemException.class)
                .isThrownBy(() -> service.requestCode(EMAIL, IP))
                .satisfies(error -> assertProblem(error, HttpStatus.TOO_MANY_REQUESTS, ProblemCode.TOO_MANY_REQUESTS));

        verify(store).recordAttempt(PLATFORM, "request", EMAIL, IP, 3, 30);
        verify(store, never()).saveCode(eq(PLATFORM), anyString(), anyString());
        verifyNoInteractions(admins, mailer);
    }

    @Test
    void successfulVerificationReturnsTheTokenUsedToCreateTheSession() {
        when(encoder.encode(PLATFORM, EMAIL, ADMIN_VERSION, CODE)).thenReturn("digest");
        when(store.recordAttempt(PLATFORM, "verify", EMAIL, IP, 5, 60)).thenReturn(true);
        when(admins.findById(EMAIL)).thenReturn(Optional.of(admin(true, ADMIN_VERSION)));
        when(store.redeemCode(eq(PLATFORM), eq(EMAIL), eq("digest"), eq(ADMIN_VERSION), anyString(), eq(TOKEN)))
                .thenReturn(true);

        String newToken = service.verify(EMAIL.toUpperCase(Locale.ROOT), CODE, IP, TOKEN);

        assertThat(newToken).matches("[A-Za-z0-9_-]{43}");
        verify(store).redeemCode(eq(PLATFORM), eq(EMAIL), eq("digest"), eq(ADMIN_VERSION), eq(newToken), eq(TOKEN));
    }

    @Test
    void returnsUnauthorizedWhenTheStoreRejectsTheCode() {
        when(encoder.encode(PLATFORM, EMAIL, ADMIN_VERSION, CODE)).thenReturn("digest");
        when(store.recordAttempt(PLATFORM, "verify", EMAIL, IP, 5, 60)).thenReturn(true);
        when(admins.findById(EMAIL)).thenReturn(Optional.of(admin(true, ADMIN_VERSION)));

        assertThatExceptionOfType(ApiProblemException.class)
                .isThrownBy(() -> service.verify(EMAIL, CODE, IP, null))
                .satisfies(error -> assertProblem(error, HttpStatus.UNAUTHORIZED, ProblemCode.UNAUTHORIZED));

        verify(store).redeemCode(eq(PLATFORM), eq(EMAIL), eq("digest"), eq(ADMIN_VERSION), anyString(), isNull());
    }

    @Test
    void disabledAdminCannotRedeemACode() {
        when(store.recordAttempt(PLATFORM, "verify", EMAIL, IP, 5, 60)).thenReturn(true);
        when(admins.findById(EMAIL)).thenReturn(Optional.of(admin(false, ADMIN_VERSION)));

        assertThatExceptionOfType(ApiProblemException.class)
                .isThrownBy(() -> service.verify(EMAIL, CODE, IP, null))
                .satisfies(error -> assertProblem(error, HttpStatus.UNAUTHORIZED, ProblemCode.UNAUTHORIZED));

        verify(store).recordAttempt(PLATFORM, "verify", EMAIL, IP, 5, 60);
        verifyNoMoreInteractions(store);
    }

    @Test
    void rateLimitedVerificationStopsBeforeAdminLookupOrRedemption() {
        assertThatExceptionOfType(ApiProblemException.class)
                .isThrownBy(() -> service.verify(EMAIL, CODE, IP, null))
                .satisfies(error -> assertProblem(error, HttpStatus.TOO_MANY_REQUESTS, ProblemCode.TOO_MANY_REQUESTS));

        verify(store).recordAttempt(PLATFORM, "verify", EMAIL, IP, 5, 60);
        verifyNoMoreInteractions(store);
        verifyNoInteractions(admins, mailer);
    }

    @Test
    void returnsSessionEmailWhenAdminIsActiveAndVersionMatches() {
        when(store.findSession(PLATFORM, TOKEN)).thenReturn(Optional.of(Map.of("email", EMAIL, "adminVersion", Long.toString(ADMIN_VERSION))));
        when(admins.findById(EMAIL)).thenReturn(Optional.of(admin(true, ADMIN_VERSION)));

        assertThat(service.sessionEmail(TOKEN)).contains(EMAIL);
    }

    @Test
    void rejectsSessionWhenAdminVersionHasChanged() {
        when(store.findSession(PLATFORM, TOKEN)).thenReturn(Optional.of(Map.of("email", EMAIL, "adminVersion", Long.toString(ADMIN_VERSION))));
        when(admins.findById(EMAIL)).thenReturn(Optional.of(admin(true, ADMIN_VERSION + 1)));

        assertThat(service.sessionEmail(TOKEN)).isEmpty();
    }

    @Test
    void rejectsSessionWhenAdminIsDisabledEvenIfVersionMatches() {
        when(store.findSession(PLATFORM, TOKEN)).thenReturn(Optional.of(Map.of("email", EMAIL, "adminVersion", Long.toString(ADMIN_VERSION))));
        when(admins.findById(EMAIL)).thenReturn(Optional.of(admin(false, ADMIN_VERSION)));

        assertThat(service.sessionEmail(TOKEN)).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    void missingSessionDoesNotLookUpAnAdmin(@Nullable String token) {
        assertThat(service.sessionEmail(token)).isEmpty();
        verifyNoInteractions(admins);
    }

    @Test
    void signOutDeletesTheRequestedSession() {
        service.signOut(TOKEN);

        verify(store).deleteSession(PLATFORM, TOKEN);
        verifyNoInteractions(admins, mailer);
    }

    private static PlatformAdmin admin(boolean active, long version) {
        return PlatformAdmin.builder().email(EMAIL).active(active).version(version).build();
    }

    private static void assertProblem(ApiProblemException error, HttpStatus status, ProblemCode code) {
        assertThat(error.getStatusCode()).isEqualTo(status);
        assertThat(error.getBody().getProperties()).containsEntry("code", code.name());
    }
}
