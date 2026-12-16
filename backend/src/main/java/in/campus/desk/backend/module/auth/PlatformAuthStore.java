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
        String emailKey = PREFIX + action + ":email:" + email;
        String addressKey = PREFIX + action + ":ip:" + address;
        List<Object> results = redis.execute((RedisCallback<List<Object>>) connection -> {
            var commands = new DefaultStringRedisConnection(connection);
            commands.multi();
            commands.incr(emailKey);
            commands.incr(addressKey);
            // NX adds an expiry only if the key does not already have one.
            commands.expire(emailKey, ATTEMPT_WINDOW.toSeconds(), ExpirationOptions.Condition.NX);
            commands.expire(addressKey, ATTEMPT_WINDOW.toSeconds(), ExpirationOptions.Condition.NX);
            return commands.exec();
        });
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
        String codeKey = codeKey(email);
        String sessionValue = adminVersion + ":" + email;
        Boolean verified = redis.execute((RedisCallback<Boolean>) connection -> {
            var commands = new DefaultStringRedisConnection(connection);
            // WATCH makes EXEC abort if another request consumes or replaces this code.
            commands.watch(codeKey.getBytes(StandardCharsets.UTF_8));
            String storedDigest = commands.get(codeKey);
            if (storedDigest == null || !MessageDigest.isEqual(
                    storedDigest.getBytes(StandardCharsets.US_ASCII),
                    expectedDigest.getBytes(StandardCharsets.US_ASCII))) {
                commands.unwatch();
                return false;
            }

            commands.multi();
            commands.setEx(sessionKey(token), AuthService.SESSION_LIFETIME.toSeconds(), sessionValue);
            commands.del(codeKey);
            if (validToken(previousToken) && !token.equals(previousToken)) {
                commands.del(sessionKey(previousToken));
            }
            List<Object> results = commands.exec();
            return results != null && !results.isEmpty();
        });
        return Boolean.TRUE.equals(verified);
    }

    /** Returns the admin email and access version recorded when the session was created. */
    Optional<Session> findSession(@Nullable String token) {
        if (!validToken(token)) {
            return Optional.empty();
        }
        String value = redis.opsForValue().get(sessionKey(token));
        if (value == null) {
            return Optional.empty();
        }
        int separator = value.indexOf(':');
        long adminVersion = Long.parseLong(value.substring(0, separator));
        return Optional.of(new Session(value.substring(separator + 1), adminVersion));
    }

    /** Removes the session for the token if it exists. */
    void deleteSession(@Nullable String token) {
        if (validToken(token)) {
            redis.delete(sessionKey(token));
        }
    }

    private static boolean validToken(@Nullable String token) {
        return token != null && token.matches("[A-Za-z0-9_-]{43}");
    }

    private static String codeKey(String email) {
        return PREFIX + "code:" + email;
    }

    private static String sessionKey(String token) {
        return PREFIX + "session:" + token;
    }

    record Session(String email, long adminVersion) {
    }
}
