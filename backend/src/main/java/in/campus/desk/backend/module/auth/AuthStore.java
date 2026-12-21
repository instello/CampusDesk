package in.campus.desk.backend.module.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.data.redis.connection.DefaultStringRedisConnection;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** Stores sign-in codes and sessions in Redis. */
@Component
public class AuthStore {
  private static final Duration CODE_LIFETIME = Duration.ofMinutes(10);
  private static final String PREFIX = "campusdesk:{auth}:";

  private final StringRedisTemplate redis;

  AuthStore(StringRedisTemplate redis) {
    this.redis = redis;
  }

  /** Replaces the previous digest and starts a fresh expiry for the code. */
  public void saveCode(String email, String digest) {
    redis.opsForValue().set(codeKey(email), digest, CODE_LIFETIME);
  }

  /**
   * Redeems a matching code exactly once. Creating the session, consuming the code, and revoking a
   * supplied previous session all happen in the same Redis transaction.
   */
  public boolean redeemCode(
      String email,
      String expectedDigest,
      long version,
      String token,
      @Nullable String previousToken,
      java.util.function.Supplier<String> accountId) {

    // 1. Locate the code by email and the new session by token.
    String codeKey = codeKey(email);
    String sessionKey = sessionKey(token);

    Boolean verified =
        redis.execute(
            (RedisCallback<Boolean>)
                connection -> {
                  var commands = new DefaultStringRedisConnection(connection);

                  // 2. Watch the code before reading it so Redis detects a concurrent resend or
                  // redemption.
                  commands.watch(codeKey.getBytes(StandardCharsets.UTF_8));

                  String storedDigest = commands.get(codeKey);

                  // 3. Stop watching and reject a missing or incorrect code without changing the
                  // session.
                  if (storedDigest == null
                      || !MessageDigest.isEqual(
                          storedDigest.getBytes(StandardCharsets.US_ASCII),
                          expectedDigest.getBytes(StandardCharsets.US_ASCII))) {
                    commands.unwatch();
                    return false;
                  }

                  // Resolve the account only after checking the digest. A concurrent resend
                  // aborts EXEC and the caller rolls back any account creation.
                  String identity;
                  try {
                    identity = accountId.get();
                  } catch (RuntimeException error) {
                    commands.unwatch();
                    throw error;
                  }
                  commands.multi();
                  commands.hSet(sessionKey, "accountId", identity);
                  commands.hSet(sessionKey, "version", Long.toString(version));
                  commands.expire(sessionKey, AuthService.SESSION_LIFETIME.toSeconds());
                  if (validToken(previousToken) && !token.equals(previousToken)) {
                    commands.del(sessionKey(previousToken));
                  }
                  commands.del(codeKey);

                  // EXEC applies all queued changes only if the watched code is unchanged.
                  List<Object> results = commands.exec();
                  return results != null && !results.isEmpty();
                });

    return Boolean.TRUE.equals(verified);
  }

  public Optional<Map<String, String>> findSession(@Nullable String token) {
    if (!validToken(token)) return Optional.empty();
    var fields = redis.<String, String>opsForHash().entries(sessionKey(token));
    if (!fields.containsKey("accountId") || !fields.containsKey("version")) return Optional.empty();
    return Optional.of(fields);
  }

  public void deleteSession(@Nullable String token) {
    if (validToken(token)) redis.delete(sessionKey(token));
  }

  private static boolean validToken(@Nullable String token) {
    return token != null && token.matches("[A-Za-z0-9_-]{43}");
  }

  private static String codeKey(String email) {
    return PREFIX + "code:SIGN_IN:" + email;
  }

  private static String sessionKey(String token) {
    return PREFIX + "sessions:" + token;
  }
}
