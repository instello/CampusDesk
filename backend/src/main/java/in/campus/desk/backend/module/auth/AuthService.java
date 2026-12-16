package in.campus.desk.backend.module.auth;

import in.campus.desk.backend.common.exceptions.ApiProblemException;
import in.campus.desk.backend.common.responses.ProblemCode;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Locale;
import java.util.Optional;

/**
 * Issues email codes and manages platform sessions in Redis. PostgreSQL holds
 * the admin's current access status and version.
 */
@Service
class AuthService {
    static final Duration SESSION_LIFETIME = Duration.ofHours(8);

    private final PlatformAdminRepository admins;
    private final PlatformAuthStore store;
    private final AuthMailer authMailer;
    private final OtpEncoder otpEncoder;
    private final SecureRandom random = new SecureRandom();

    AuthService(PlatformAdminRepository admins, PlatformAuthStore store, AuthMailer authMailer,
                OtpEncoder otpEncoder) {
        this.admins = admins;
        this.store = store;
        this.authMailer = authMailer;
        this.otpEncoder = otpEncoder;
    }

    /**
     * Normalizes the email and applies the request limits for that email and client IP.
     * For an active admin, generates a six-digit code, replaces any previous code
     * with its keyed digest in Redis, and queues delivery by email. The code expires
     * after ten minutes. Unknown and disabled addresses count toward the same limits.
     *
     * @throws ApiProblemException with status 429 when either limit is exceeded
     */
    void requestCode(String email, String address) {
        email = normalize(email);
        rateLimit("request", email, address, 3, 30);
        var admin = activeAdmin(email);
        if (admin.isEmpty()) {
            return;
        }
        String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
        store.saveCode(email, otpEncoder.encode(email, admin.get().getVersion(), code));
        authMailer.sendOneTimeCodeEmail(email, code);
    }

    /**
     * Applies verification limits and checks that the email belongs to an active admin.
     * Redeems the code for an eight-hour session and revokes any previous session
     * supplied with the request.
     *
     * @return the opaque token to put in the new session cookie
     * @throws ApiProblemException with status 401 when verification fails or 429 when rate-limited
     */
    String verify(String email, String code, String address, @Nullable String previousToken) {
        email = normalize(email);
        rateLimit("verify", email, address, 5, 60);
        PlatformAdmin admin = activeAdmin(email).orElseThrow(AuthService::invalidCode);
        byte[] randomBytes = new byte[32];
        random.nextBytes(randomBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        long adminVersion = admin.getVersion();
        String expectedDigest = otpEncoder.encode(email, adminVersion, code);
        if (!store.redeemCode(email, expectedDigest, adminVersion, token, previousToken)) {
            throw invalidCode();
        }
        return token;
    }

    /**
     * Looks up the session in Redis and checks the admin's current access in PostgreSQL.
     * The admin must still be active and their access version must match the session.
     *
     * @return the admin email, or an empty result for an invalid, expired, or revoked session
     */
    Optional<String> sessionEmail(@Nullable String token) {
        return store.findSession(token).flatMap(session -> {
            String email = session.get("email");
            String version = session.get("adminVersion");
            return activeAdmin(email)
                    .filter(admin -> Long.toString(admin.getVersion()).equals(version))
                    .map(admin -> email);
        });
    }

    /**
     * Deletes the session associated with the supplied token.
     * Missing, malformed, and already-revoked tokens have no effect.
     */
    void signOut(@Nullable String token) {
        store.deleteSession(token);
    }

    /**
     * Trims surrounding whitespace and lowercases the email independent of the server locale.
     * Provisioning and sign-in use this same representation to look up an admin.
     */
    static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private Optional<PlatformAdmin> activeAdmin(String email) {
        return admins.findById(email).filter(PlatformAdmin::isActive);
    }

    private void rateLimit(String action, String email, String address, long emailLimit, long addressLimit) {
        if (!store.recordAttempt(action, email, address, emailLimit, addressLimit)) {
            throw new ApiProblemException(HttpStatus.TOO_MANY_REQUESTS,
                    ProblemCode.TOO_MANY_REQUESTS, "Too many attempts. Try again later.");
        }
    }

    private static ApiProblemException invalidCode() {
        return new ApiProblemException(HttpStatus.UNAUTHORIZED,
                ProblemCode.UNAUTHORIZED, "The sign-in code is invalid or expired.");
    }
}
