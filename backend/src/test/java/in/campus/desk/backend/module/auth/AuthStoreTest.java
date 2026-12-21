package in.campus.desk.backend.module.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.redis.testcontainers.RedisContainer;
import in.campus.desk.backend.testcontainers.RedisTestConfiguration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.redis.test.autoconfigure.DataRedisTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;

@DataRedisTest
@Import({AuthStore.class, RedisTestConfiguration.class})
class AuthStoreTest {
  private static final String PREFIX = "campusdesk:{auth}:";
  private static final String EMAIL = "admin@example.edu";
  private static final String IP = "192.0.2.10";
  private static final String DIGEST = "a".repeat(64);
  private static final String REPLACEMENT_DIGEST = "b".repeat(64);
  private static final String FIRST_TOKEN = "c".repeat(43);
  private static final String SECOND_TOKEN = "d".repeat(43);
  private static final long ADMIN_VERSION = 3;

  private final AuthStore store;
  private final StringRedisTemplate redisTemplate;
  private final RedisContainer redisContainer;

  @Autowired
  AuthStoreTest(AuthStore store, StringRedisTemplate redisTemplate, RedisContainer redisContainer) {
    this.store = store;
    this.redisTemplate = redisTemplate;
    this.redisContainer = redisContainer;
  }

  @BeforeEach
  void resetRedis() {
    // Only clear the Docker test instance, even if the connection configuration changes.
    assertThat(redisTemplate.getConnectionFactory())
        .isInstanceOfSatisfying(
            LettuceConnectionFactory.class,
            factory -> {
              assertThat(factory.getHostName()).isEqualTo(redisContainer.getHost());
              assertThat(factory.getPort()).isEqualTo(redisContainer.getRedisPort());
            });
    redisTemplate.execute(
        (RedisCallback<Void>)
            connection -> {
              connection.serverCommands().flushDb();
              return null;
            });
  }

  @Test
  void newCodeReplacesPreviousCodeAndCanOnlyBeRedeemedOnce() {
    store.saveCode(EMAIL, DIGEST);
    store.saveCode(EMAIL, REPLACEMENT_DIGEST);
    assertThat(redisTemplate.getExpire(PREFIX + "code:SIGN_IN:" + EMAIL)).isBetween(1L, 600L);

    assertThat(store.redeemCode(EMAIL, DIGEST, ADMIN_VERSION, FIRST_TOKEN, null, () -> "id"))
        .isFalse();
    assertThat(
            store.redeemCode(
                EMAIL, REPLACEMENT_DIGEST, ADMIN_VERSION, FIRST_TOKEN, null, () -> "id"))
        .isTrue();
    assertThat(
            store.redeemCode(
                EMAIL, REPLACEMENT_DIGEST, ADMIN_VERSION, SECOND_TOKEN, null, () -> "id"))
        .isFalse();

    assertThat(store.findSession(FIRST_TOKEN))
        .contains(Map.of("accountId", "id", "version", Long.toString(ADMIN_VERSION)));
    assertThat(store.findSession(SECOND_TOKEN)).isEmpty();
    String key = PREFIX + "sessions:" + FIRST_TOKEN;
    assertThat(redisTemplate.opsForHash().entries(key))
        .containsEntry("accountId", "id")
        .containsEntry("version", Long.toString(ADMIN_VERSION));
    assertThat(redisTemplate.getExpire(key)).isBetween(1L, 28_800L);
  }

  @Test
  void concurrentRedemptionCreatesExactlyOneSession() throws Exception {
    store.saveCode(EMAIL, DIGEST);
    var ready = new CountDownLatch(2);
    var start = new CountDownLatch(1);

    try (var executor = Executors.newFixedThreadPool(2)) {
      var attempts =
          Stream.of(FIRST_TOKEN, SECOND_TOKEN)
              .map(
                  token ->
                      executor.submit(
                          () -> {
                            ready.countDown();
                            if (!start.await(5, TimeUnit.SECONDS)) {
                              throw new IllegalStateException(
                                  "Timed out waiting to start redemption");
                            }
                            return store.redeemCode(
                                EMAIL, DIGEST, ADMIN_VERSION, token, null, () -> "id");
                          }))
              .toList();

      boolean bothReady = ready.await(5, TimeUnit.SECONDS);
      start.countDown();
      assertThat(bothReady).isTrue();
      boolean firstSucceeded = attempts.get(0).get(5, TimeUnit.SECONDS);
      boolean secondSucceeded = attempts.get(1).get(5, TimeUnit.SECONDS);
      assertThat(List.of(firstSucceeded, secondSucceeded)).containsExactlyInAnyOrder(true, false);
      assertThat(store.findSession(FIRST_TOKEN).isPresent()).isEqualTo(firstSucceeded);
      assertThat(store.findSession(SECOND_TOKEN).isPresent()).isEqualTo(secondSucceeded);
    }
  }

  @Test
  void onlySuccessfulRedemptionRevokesThePreviousSession() {
    store.saveCode(EMAIL, DIGEST);
    assertThat(store.redeemCode(EMAIL, DIGEST, ADMIN_VERSION, FIRST_TOKEN, null, () -> "id"))
        .isTrue();
    store.saveCode(EMAIL, REPLACEMENT_DIGEST);

    assertThat(
            store.redeemCode(EMAIL, DIGEST, ADMIN_VERSION, SECOND_TOKEN, FIRST_TOKEN, () -> "id"))
        .isFalse();
    assertThat(store.findSession(FIRST_TOKEN)).isPresent();
    assertThat(store.findSession(SECOND_TOKEN)).isEmpty();

    assertThat(
            store.redeemCode(
                EMAIL, REPLACEMENT_DIGEST, ADMIN_VERSION, SECOND_TOKEN, FIRST_TOKEN, () -> "id"))
        .isTrue();
    assertThat(store.findSession(FIRST_TOKEN)).isEmpty();
    assertThat(store.findSession(SECOND_TOKEN))
        .contains(Map.of("accountId", "id", "version", Long.toString(ADMIN_VERSION)));
  }

  @Test
  void deletedSessionCannotBeLookedUp() {
    store.saveCode(EMAIL, DIGEST);
    assertThat(store.redeemCode(EMAIL, DIGEST, ADMIN_VERSION, FIRST_TOKEN, null, () -> "id"))
        .isTrue();

    store.deleteSession(FIRST_TOKEN);

    assertThat(store.findSession(FIRST_TOKEN)).isEmpty();
  }
}
