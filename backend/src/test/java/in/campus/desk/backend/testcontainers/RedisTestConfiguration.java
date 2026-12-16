package in.campus.desk.backend.testcontainers;

import com.redis.testcontainers.RedisContainer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;

@TestConfiguration(proxyBeanMethods = false)
public class RedisTestConfiguration {

        @Bean
        @ServiceConnection
        RedisContainer redisContainer() {
            return new RedisContainer("redis:8-alpine");
        }
}
