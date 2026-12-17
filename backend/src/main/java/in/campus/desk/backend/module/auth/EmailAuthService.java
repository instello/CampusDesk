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
import java.util.function.Function;

@Service
@lombok.RequiredArgsConstructor
public class EmailAuthService {
    public static final Duration SESSION_LIFETIME = Duration.ofHours(8);

    private final AuthStore store;
    private final AuthMailer authMailer;
    private final OtpEncoder otpEncoder;
    private final SecureRandom random = new SecureRandom();

    // Resolve eligibility after rate limiting, including on verification.
    public void requestCode(AuthScope scope, String email, String address,
                            Function<String, Optional<Long>> accessVersion) {
        email = normalize(email);
        rateLimit(scope, "request", email, address, 3, 30);
        var version = accessVersion.apply(email);
        if (version.isEmpty()) {
            return;
        }
        String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
        store.saveCode(scope, email, otpEncoder.encode(scope, email, version.get(), code));
        authMailer.sendOneTimeCodeEmail(email, code);
    }

    public String verify(AuthScope scope, String email, String code, String address,
                         @Nullable String previousToken, Function<String, Optional<Long>> accessVersion) {
        email = normalize(email);
        rateLimit(scope, "verify", email, address, 5, 60);
        long version = accessVersion.apply(email).orElseThrow(EmailAuthService::invalidCode);
        String digest = otpEncoder.encode(scope, email, version, code);
        byte[] randomBytes = new byte[32];
        random.nextBytes(randomBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        if (!store.redeemCode(scope, email, digest, version, token, previousToken)) {
            throw invalidCode();
        }
        return token;
    }

    public Optional<String> sessionEmail(AuthScope scope, @Nullable String token,
                                         Function<String, Optional<Long>> accessVersion) {
        return store.findSession(scope, token).flatMap(session -> {
            String email = session.get("email");
            return accessVersion.apply(email)
                    .filter(version -> version.toString().equals(session.get(scope.versionField)))
                    .map(version -> email);
        });
    }

    public void signOut(AuthScope scope, @Nullable String token) {
        store.deleteSession(scope, token);
    }

    public static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private void rateLimit(AuthScope scope, String action, String email, String address, long emailLimit, long addressLimit) {
        if (!store.recordAttempt(scope, action, email, address, emailLimit, addressLimit)) {
            throw new ApiProblemException(HttpStatus.TOO_MANY_REQUESTS,
                    ProblemCode.TOO_MANY_REQUESTS, "Too many attempts. Try again later.");
        }
    }

    private static ApiProblemException invalidCode() {
        return new ApiProblemException(HttpStatus.UNAUTHORIZED,
                ProblemCode.UNAUTHORIZED, "The sign-in code is invalid or expired.");
    }
}
