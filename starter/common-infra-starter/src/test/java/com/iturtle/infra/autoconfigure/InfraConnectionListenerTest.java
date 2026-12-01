package com.iturtle.infra.autoconfigure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

class InfraConnectionListenerTest {

    @Test
    void connectionValuesMoveToSpringKeysUnlessServiceSetThem() {
        StandardEnvironment environment = environment(Map.of(
                "iturtle.infra.message-queue.enabled", "true",
                "iturtle.infra.message-queue.region", "ap-northeast-2",
                "iturtle.infra.message-queue.endpoint", "http://localhost:9324",
                "iturtle.infra.redis.enabled", "true",
                "iturtle.infra.redis.host", "redis.local",
                "iturtle.infra.redis.password", "pw",
                "iturtle.infra.redis.timeout", "2s",
                "iturtle.infra.redis.connect-timeout", "3s",
                "spring.data.redis.host", "service-wins"));

        InfraConnectionListener.apply(environment);

        assertEquals("ap-northeast-2", environment.getProperty("spring.cloud.aws.region.static"));
        assertEquals("http://localhost:9324", environment.getProperty("spring.cloud.aws.sqs.endpoint"));
        assertEquals("fail", environment.getProperty("spring.cloud.aws.sqs.queue-not-found-strategy"));
        assertEquals("service-wins", environment.getProperty("spring.data.redis.host"));
        assertEquals("pw", environment.getProperty("spring.data.redis.password"));
        assertEquals("2s", environment.getProperty("spring.data.redis.timeout"));
        assertEquals("3s", environment.getProperty("spring.data.redis.connect-timeout"));
    }

    @Test
    void blankOrDisabledValuesAreNotPassed() {
        Map<String, Object> values = new HashMap<>(Map.of(
                "iturtle.infra.message-queue.enabled", "true",
                "iturtle.infra.message-queue.access-key", "",
                "iturtle.infra.redis.host", "redis.local"));
        StandardEnvironment environment = environment(values);

        InfraConnectionListener.apply(environment);

        assertNull(environment.getProperty("spring.cloud.aws.credentials.access-key"), "비운 키는 넘기지 않는다 — SDK 기본 체인");
        assertNull(environment.getProperty("spring.data.redis.host"), "redis.enabled 가 없으면 넘기지 않는다");
    }

    private static StandardEnvironment environment(Map<String, Object> values) {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("application", values));
        return environment;
    }
}
