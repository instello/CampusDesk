package in.campus.desk.backend.module.auth;

import static in.campus.desk.backend.module.auth.AuthScope.PLATFORM;
import com.redis.testcontainers.RedisContainer;
import in.campus.desk.backend.testcontainers.RedisTestConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.redis.test.autoconfigure.DataRedisTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@DataRedisTest
@Import({AuthStore.class, RedisTestConfiguration.class})
class AuthStoreTest {
    private static final String PREFIX = "campusdesk:{platform-auth}:";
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
                .isInstanceOfSatisfying(LettuceConnectionFactory.class, factory -> {
                    assertThat(factory.getHostName()).isEqualTo(redisContainer.getHost());
                    assertThat(factory.getPort()).isEqualTo(redisContainer.getRedisPort());
                });
        redisTemplate.execute((RedisCallback<Void>) connection -> {
            connection.serverCommands().flushDb();
            return null;
        });
    }

    @Test
    void readsAndRevokesSessionsIssuedBeforeTheHashMigration() {
        String key = PREFIX + "session:" + FIRST_TOKEN;
        redisTemplate.opsForValue().set(key, ADMIN_VERSION + ":" + EMAIL, Duration.ofMinutes(10));
        assertThat(store.findSession(PLATFORM, FIRST_TOKEN)).contains(Map.of("email", EMAIL, "adminVersion", Long.toString(ADMIN_VERSION)));

        store.deleteSession(PLATFORM, FIRST_TOKEN);
        assertThat(redisTemplate.hasKey(key)).isFalse();
    }

    @Test
    void signingInAgainRevokesThePreviousLegacySession() {
        String key = PREFIX + "session:" + FIRST_TOKEN;
        redisTemplate.opsForValue().set(key, ADMIN_VERSION + ":" + EMAIL, Duration.ofMinutes(10));
        store.saveCode(PLATFORM, EMAIL, DIGEST);

        assertThat(store.redeemCode(PLATFORM, EMAIL, DIGEST, ADMIN_VERSION, SECOND_TOKEN, FIRST_TOKEN)).isTrue();
        assertThat(redisTemplate.hasKey(key)).isFalse();
        assertThat(store.findSession(PLATFORM, SECOND_TOKEN)).contains(Map.of("email", EMAIL, "adminVersion", Long.toString(ADMIN_VERSION)));
    }

    @Test
    void countsAttemptsAgainstBothEmailAndIpLimits() {
        assertThat(store.recordAttempt(PLATFORM, "request", EMAIL, IP, 1, 2)).isTrue();
        assertThat(store.recordAttempt(PLATFORM, "request", EMAIL, IP, 1, 2)).isFalse();

        // The rejected attempt still counted against the shared IP limit.
        assertThat(store.recordAttempt(PLATFORM, "request", "other@example.edu", IP, 1, 2)).isFalse();
        assertThat(store.recordAttempt(PLATFORM, "verify", EMAIL, IP, 1, 2)).isTrue();
    }

    @Test
    void laterAttemptsKeepTheExistingCounterExpiration() {
        String emailCounter = PREFIX + "request:email:" + EMAIL;
        String ipCounter = PREFIX + "request:ip:" + IP;
        assertThat(store.recordAttempt(PLATFORM, "request", EMAIL, IP, 3, 30)).isTrue();
        for (String key : List.of(emailCounter, ipCounter)) {
            assertThat(redisTemplate.getExpire(key)).isBetween(1L, 600L);
            assertThat(redisTemplate.expire(key, Duration.ofSeconds(30))).isTrue();
        }

        assertThat(store.recordAttempt(PLATFORM, "request", EMAIL, IP, 3, 30)).isTrue();

        for (String key : List.of(emailCounter, ipCounter)) {
            assertThat(redisTemplate.getExpire(key)).isBetween(1L, 30L);
            assertThat(redisTemplate.opsForValue().get(key)).isEqualTo("2");
        }
    }

    @Test
    void newCodeReplacesPreviousCodeAndCanOnlyBeRedeemedOnce() {
        store.saveCode(PLATFORM, EMAIL, DIGEST);
        store.saveCode(PLATFORM, EMAIL, REPLACEMENT_DIGEST);
        assertThat(redisTemplate.getExpire(PREFIX + "code:" + EMAIL)).isBetween(1L, 600L);

        assertThat(store.redeemCode(PLATFORM, EMAIL, DIGEST, ADMIN_VERSION, FIRST_TOKEN, null)).isFalse();
        assertThat(store.redeemCode(PLATFORM, EMAIL, REPLACEMENT_DIGEST, ADMIN_VERSION, FIRST_TOKEN, null)).isTrue();
        assertThat(store.redeemCode(PLATFORM, EMAIL, REPLACEMENT_DIGEST, ADMIN_VERSION, SECOND_TOKEN, null)).isFalse();

        assertThat(store.findSession(PLATFORM, FIRST_TOKEN)).contains(Map.of("email", EMAIL, "adminVersion", Long.toString(ADMIN_VERSION)));
        assertThat(store.findSession(PLATFORM, SECOND_TOKEN)).isEmpty();
        String key = PREFIX + "platform-admin:sessions:" + FIRST_TOKEN;
        assertThat(redisTemplate.opsForHash().entries(key))
                .containsEntry("email", EMAIL)
                .containsEntry("adminVersion", Long.toString(ADMIN_VERSION));
        assertThat(redisTemplate.getExpire(key)).isBetween(1L, 28_800L);
    }

    @Test
    void concurrentRedemptionCreatesExactlyOneSession() throws Exception {
        store.saveCode(PLATFORM, EMAIL, DIGEST);
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var attempts = Stream.of(FIRST_TOKEN, SECOND_TOKEN)
                    .map(token -> executor.submit(() -> {
                        ready.countDown();
                        if (!start.await(5, TimeUnit.SECONDS)) {
                            throw new IllegalStateException("Timed out waiting to start redemption");
                        }
                        return store.redeemCode(PLATFORM, EMAIL, DIGEST, ADMIN_VERSION, token, null);
                    }))
                    .toList();

            boolean bothReady = ready.await(5, TimeUnit.SECONDS);
            start.countDown();
            assertThat(bothReady).isTrue();
            boolean firstSucceeded = attempts.get(0).get(5, TimeUnit.SECONDS);
            boolean secondSucceeded = attempts.get(1).get(5, TimeUnit.SECONDS);
            assertThat(List.of(firstSucceeded, secondSucceeded)).containsExactlyInAnyOrder(true, false);
            assertThat(store.findSession(PLATFORM, FIRST_TOKEN).isPresent()).isEqualTo(firstSucceeded);
            assertThat(store.findSession(PLATFORM, SECOND_TOKEN).isPresent()).isEqualTo(secondSucceeded);
        }
    }

    @Test
    void onlySuccessfulRedemptionRevokesThePreviousSession() {
        store.saveCode(PLATFORM, EMAIL, DIGEST);
        assertThat(store.redeemCode(PLATFORM, EMAIL, DIGEST, ADMIN_VERSION, FIRST_TOKEN, null)).isTrue();
        store.saveCode(PLATFORM, EMAIL, REPLACEMENT_DIGEST);

        assertThat(store.redeemCode(PLATFORM, EMAIL, DIGEST, ADMIN_VERSION, SECOND_TOKEN, FIRST_TOKEN)).isFalse();
        assertThat(store.findSession(PLATFORM, FIRST_TOKEN)).isPresent();
        assertThat(store.findSession(PLATFORM, SECOND_TOKEN)).isEmpty();

        assertThat(store.redeemCode(PLATFORM, EMAIL, REPLACEMENT_DIGEST, ADMIN_VERSION, SECOND_TOKEN, FIRST_TOKEN)).isTrue();
        assertThat(store.findSession(PLATFORM, FIRST_TOKEN)).isEmpty();
        assertThat(store.findSession(PLATFORM, SECOND_TOKEN)).contains(Map.of("email", EMAIL, "adminVersion", Long.toString(ADMIN_VERSION)));
    }

    @Test
    void deletedSessionCannotBeLookedUp() {
        store.saveCode(PLATFORM, EMAIL, DIGEST);
        assertThat(store.redeemCode(PLATFORM, EMAIL, DIGEST, ADMIN_VERSION, FIRST_TOKEN, null)).isTrue();

        store.deleteSession(PLATFORM, FIRST_TOKEN);

        assertThat(store.findSession(PLATFORM, FIRST_TOKEN)).isEmpty();
    }

    @Test
    void setupCannotRedeemOrRevokePlatformCredentials() {
        store.saveCode(PLATFORM, EMAIL, DIGEST);
        assertThat(store.redeemCode(AuthScope.CAMPUS_SETUP, EMAIL, DIGEST, 0, FIRST_TOKEN, null)).isFalse();
        assertThat(store.redeemCode(PLATFORM, EMAIL, DIGEST, ADMIN_VERSION, FIRST_TOKEN, null)).isTrue();
        assertThat(store.findSession(AuthScope.CAMPUS_SETUP, FIRST_TOKEN)).isEmpty();
        store.deleteSession(AuthScope.CAMPUS_SETUP, FIRST_TOKEN);
        assertThat(store.findSession(PLATFORM, FIRST_TOKEN)).isPresent();
    }
}
