package in.campus.desk.backend.module.auth;

import in.campus.desk.backend.common.exceptions.ApiProblemException;
import in.campus.desk.backend.common.responses.ProblemCode;
import in.campus.desk.backend.module.auth.dto.SessionResponse;
import in.campus.desk.backend.module.campus.repository.CampusMemberRepository;
import in.campus.desk.backend.module.platformAuth.PlatformAdmin;
import in.campus.desk.backend.module.platformAuth.PlatformAdminRepository;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {
    static final Duration SESSION_LIFETIME = Duration.ofHours(8);

    private final AccountRepository accounts;
    private final PlatformAdminRepository admins;
    private final CampusMemberRepository members;
    private final AuthMailer mailer;
    private final OtpEncoder encoder;
    private final SecureRandom random = new SecureRandom();
    private final AuthStore store;

    public static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    public void requestCode(String email) {
        String normalized = normalize(email);
        var version = accessVersion(normalized);
        if (version.isEmpty()) return;

        String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
        store.saveCode(normalized, encoder.encode(normalized, version.get(), code));
        mailer.sendOneTimeCodeEmail(normalized, code);
    }

    @Transactional
    public String verify(String email, String code, @Nullable String previousToken) {
        String normalized = normalize(email);
        long version = accessVersion(normalized).orElseThrow(AuthService::invalidCode);
        String digest = encoder.encode(normalized, version, code);
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        boolean verified = store.redeemCode(normalized, digest, version, token, previousToken, () -> {
            accounts.verifyEmail(normalized);
            return accounts.findByEmailAddress(normalized).filter(Account::isActive)
                    .orElseThrow(AuthService::invalidCode).getId().toString();
        });
        if (!verified) throw invalidCode();
        return token;
    }

    private static ApiProblemException invalidCode() {
        return new ApiProblemException(HttpStatus.UNAUTHORIZED,
                ProblemCode.UNAUTHORIZED, "The sign-in code is invalid or expired.");
    }

    private Optional<Long> accessVersion(String email) {
        var account = accounts.findByEmailAddress(email);
        if (account.isEmpty()) return Optional.of(0L);
        return account.filter(Account::isActive).map(Account::getVersion);
    }

    public Optional<String> sessionEmail(@Nullable String token) {
        return store.findSession(token).flatMap(fields -> {
            try {
                return accounts.findById(UUID.fromString(fields.get("accountId")))
                        .filter(a -> a.isActive() && a.getEmailVerifiedAt() != null)
                        .filter(a -> Long.toString(a.getVersion()).equals(fields.get("version")))
                        .map(Account::getEmailAddress);
            } catch (IllegalArgumentException malformed) {
                return Optional.empty();
            }
        });
    }

    public boolean isAdmin(String email) {
        return admins.findById(email).filter(PlatformAdmin::isActive)
                .filter(a -> email.equals(a.getAccount().getEmailAddress())).isPresent();
    }

    public SessionResponse session(String email) {
        var account = accounts.findByEmailAddressAndEmailVerifiedAtIsNotNull(email)
                .filter(Account::isActive).orElseThrow(AuthService::invalidCode);
        var memberships = members.findByAccountIdAndActiveTrue(account.getId()).stream().map(member -> {
            var campus = member.getCampus();
            return new SessionResponse.Membership(campus.getId(), campus.getName(), campus.getSlug(), member.getRole());
        }).toList();
        return new SessionResponse(account.getId(), email, isAdmin(email), memberships);
    }

    public void signOut(@Nullable String token) {
        store.deleteSession(token);
    }
}
