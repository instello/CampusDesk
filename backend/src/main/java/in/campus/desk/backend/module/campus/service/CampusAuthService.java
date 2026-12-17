package in.campus.desk.backend.module.campus.service;

import in.campus.desk.backend.module.auth.EmailAuthService;
import in.campus.desk.backend.module.campus.repository.CampusAccountRepository;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.util.Optional;

import static in.campus.desk.backend.module.auth.AuthScope.CAMPUS_SETUP;

/** A setup session verifies an email before the representative has any campus membership. */
@Service
@RequiredArgsConstructor
public class CampusAuthService {
    private final EmailAuthService auth;
    private final CampusAccountRepository accounts;

    public void requestCode(String email, String address) {
        auth.requestCode(CAMPUS_SETUP, email, address, CampusAuthService::setupVersion);
    }

    public String verify(String email, String code, String address, @Nullable String previousToken) {
        String normalized = EmailAuthService.normalize(email);
        String token = auth.verify(CAMPUS_SETUP, normalized, code, address, previousToken,
                CampusAuthService::setupVersion);
        try {
            accounts.verifyEmail(normalized);
            return token;
        } catch (RuntimeException failure) {
            signOut(token);
            throw failure;
        }
    }

    public Optional<String> sessionEmail(@Nullable String token) {
        return auth.sessionEmail(CAMPUS_SETUP, token, CampusAuthService::setupVersion);
    }

    public void signOut(@Nullable String token) {
        auth.signOut(CAMPUS_SETUP, token);
    }

    // Setup is open to new applicants, so there is no existing access version to check.
    private static Optional<Long> setupVersion(String email) {
        return Optional.of(0L);
    }
}
