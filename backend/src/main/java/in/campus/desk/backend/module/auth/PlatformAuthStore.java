package in.campus.desk.backend.module.auth;

import org.jspecify.annotations.Nullable;
import org.springframework.data.redis.connection.DefaultStringRedisConnection;
import org.springframework.data.redis.connection.ExpirationOptions;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Stores platform sign-in codes, attempt counters, and sessions in Redis. */
@Component
class PlatformAuthStore {
    private static final String PREFIX = "campusdesk:{platform-auth}:";
    private static final Duration CODE_LIFETIME = Duration.ofMinutes(10);
    private static final Duration ATTEMPT_WINDOW = Duration.ofMinutes(10);

    private final StringRedisTemplate redis;

    PlatformAuthStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** Counts the attempt against both limits and returns whether it can proceed. */
    boolean recordAttempt(String action, String email, String address, long emailLimit, long addressLimit) {
        // 1. Track email and IP limits separately for each action.
        String emailKey = PREFIX + action + ":email:" + email;
        String addressKey = PREFIX + action + ":ip:" + address;

        // 2. Use one Redis connection for the whole transaction.
        List<Object> results = redis.execute((RedisCallback<List<Object>>) connection -> {
            var commands = new DefaultStringRedisConnection(connection);

            // 3. MULTI queues both increments, so even rejected attempts count toward both limits.
            commands.multi();
            commands.incr(emailKey);
            commands.incr(addressKey);

            // 4. NX starts the ten-minute window only once. Later attempts keep the original expiry.
            commands.expire(emailKey, ATTEMPT_WINDOW.toSeconds(), ExpirationOptions.Condition.NX);
            commands.expire(addressKey, ATTEMPT_WINDOW.toSeconds(), ExpirationOptions.Condition.NX);

            // 5. EXEC runs the queued commands together and returns results in the same order.
            return commands.exec();
        });

        // 6. The first two results are the updated counts. Both must be within their limits.
        long emailCount = (Long) results.get(0);
        long addressCount = (Long) results.get(1);
        return emailCount <= emailLimit && addressCount <= addressLimit;
    }

    /** Replaces the previous digest and starts a fresh expiry for the code. */
    void saveCode(String email, String digest) {
        redis.opsForValue().set(codeKey(email), digest, CODE_LIFETIME);
    }

    /**
     * Redeems a matching code exactly once. Creating the session, consuming the code,
     * and revoking a supplied previous session all happen in the same Redis transaction.
     */
    boolean redeemCode(String email, String expectedDigest, long adminVersion,
                       String token, @Nullable String previousToken) {

        // 1. Locate the code by email and the new session by token.
        String codeKey = codeKey(email);
        String sessionKey = sessionKey(token);

        Boolean verified = redis.execute((RedisCallback<Boolean>) connection -> {
            var commands = new DefaultStringRedisConnection(connection);

            // 2. Watch the code before reading it so Redis detects a concurrent resend or redemption.
            commands.watch(codeKey.getBytes(StandardCharsets.UTF_8));

            String storedDigest = commands.get(codeKey);

            // 3. Stop watching and reject a missing or incorrect code without changing the session.
            if (storedDigest == null || !MessageDigest.isEqual(
                    storedDigest.getBytes(StandardCharsets.US_ASCII),
                    expectedDigest.getBytes(StandardCharsets.US_ASCII))) {
                commands.unwatch();
                return false;
            }

            // 4. Queue the new session and its expiration in the same transaction.
            commands.multi();
            commands.hSet(sessionKey, "email", email);
            commands.hSet(sessionKey, "adminVersion", Long.toString(adminVersion));
            commands.expire(sessionKey, AuthService.SESSION_LIFETIME.toSeconds());

            // 5. Consume the code and revoke the previous session in either storage format.
            commands.del(codeKey);

            if (validToken(previousToken) && !token.equals(previousToken)) {
                commands.del(sessionKey(previousToken), legacySessionKey(previousToken));
            }

            // 6. EXEC applies all queued changes only if the watched code is unchanged.
            List<Object> results = commands.exec();
            return results != null && !results.isEmpty();
        });

        return Boolean.TRUE.equals(verified);
    }

    /** Returns the admin email and access version recorded when the session was created. */
    Optional<Map<String, String>> findSession(@Nullable String token) {
        if (!validToken(token)) {
            return Optional.empty();
        }
        var fields = redis.<String, String>opsForHash().entries(sessionKey(token));
        if (fields.isEmpty()) {
            return findLegacySession(token);
        }
        if (!fields.containsKey("email") || !fields.containsKey("adminVersion")) {
            return Optional.empty();
        }
        return Optional.of(fields);
    }

    // Sessions issued before the hash migration expire within eight hours.
    private Optional<Map<String, String>> findLegacySession(String token) {
        String value = redis.opsForValue().get(legacySessionKey(token));
        if (value == null) {
            return Optional.empty();
        }
        int separator = value.indexOf(':');
        return Optional.of(Map.of("email", value.substring(separator + 1),
                "adminVersion", value.substring(0, separator)));
    }

    /** Removes the session for the token if it exists. */
    void deleteSession(@Nullable String token) {
        if (validToken(token)) {
            redis.delete(List.of(sessionKey(token), legacySessionKey(token)));
        }
    }

    private static boolean validToken(@Nullable String token) {
        return token != null && token.matches("[A-Za-z0-9_-]{43}");
    }

    private static String codeKey(String email) {
        return PREFIX + "code:" + email;
    }

    private static String sessionKey(String token) {
        return PREFIX + "platform-admin:sessions:" + token;
    }

    private static String legacySessionKey(String token) {
        return PREFIX + "session:" + token;
    }
}
