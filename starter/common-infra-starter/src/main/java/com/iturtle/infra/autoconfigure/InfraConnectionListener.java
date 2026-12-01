package com.iturtle.infra.autoconfigure;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.util.StringUtils;

/**
 * {@code iturtle.infra.*} 에 적은 연결 값을 Spring 이 읽는 키로 넘긴다. 클라이언트는 지금처럼 Spring Cloud AWS / Spring Boot 가 만든다.
 * <pre>
 * iturtle:
 *   infra:
 *     message-queue:                # → spring.cloud.aws.*
 *       region: ap-northeast-2      #   region.static
 *       endpoint: http://localhost:9324   # sqs.endpoint (로컬 ElasticMQ. 비우면 AWS)
 *       access-key: ...             #   credentials.access-key
 *       secret-key: ...             #   credentials.secret-key
 *     redis:                        # → spring.data.redis.*
 *       host: localhost
 *       port: 6379
 *       password: ...
 *       timeout: 2s               #   명령 응답을 기다리는 시간
 *       connect-timeout: 2s       #   연결을 기다리는 시간
 * </pre>
 * 비운 값은 넘기지 않는다 — AWS 는 SDK 기본 체인(AWS_ACCESS_KEY_ID · IAM 역할), Redis 는 Boot 기본(localhost:6379)을 쓴다.
 * SQS 를 켜면 발행 쪽도 없는 큐를 만들지 않게 {@code spring.cloud.aws.sqs.queue-not-found-strategy=fail} 을 둔다(리스너 팩토리와 같은 정책).
 * 우선순위가 가장 낮아, 서비스가 {@code spring.*} 에 같은 키를 직접 적으면 그 값이 쓰인다. 그 밖의 상세 설정(풀 등)은 서비스가 {@code spring.*} 에 적는다.
 * Boot 3 와 4 에서 EnvironmentPostProcessor 의 패키지가 다르므로 양쪽에 있는 이벤트로 구현한다(HttpClientDefaultsListener 와 같다).
 * <p>
 * 값은 설정을 다 읽은 순간에 한 번 옮긴다. 그 뒤에 들어오는 값(시험의 {@code @DynamicPropertySource} 등)은 보지 못해
 * 조용히 기본 주소로 붙으므로, 그런 곳에서는 {@code spring.*} 키(예: {@code spring.data.redis.host})를 직접 넣는다.
 */
public class InfraConnectionListener implements ApplicationListener<ApplicationEnvironmentPreparedEvent> {

    static final String PROPERTY_SOURCE_NAME = "iturtleInfraConnection";

    private static final Map<String, String> MESSAGE_QUEUE = Map.of(
            "iturtle.infra.message-queue.region", "spring.cloud.aws.region.static",
            "iturtle.infra.message-queue.endpoint", "spring.cloud.aws.sqs.endpoint",
            "iturtle.infra.message-queue.access-key", "spring.cloud.aws.credentials.access-key",
            "iturtle.infra.message-queue.secret-key", "spring.cloud.aws.credentials.secret-key");

    private static final Map<String, String> REDIS = Map.of(
            "iturtle.infra.redis.host", "spring.data.redis.host",
            "iturtle.infra.redis.port", "spring.data.redis.port",
            "iturtle.infra.redis.password", "spring.data.redis.password",
            "iturtle.infra.redis.timeout", "spring.data.redis.timeout",
            "iturtle.infra.redis.connect-timeout", "spring.data.redis.connect-timeout");

    @Override
    public void onApplicationEvent(ApplicationEnvironmentPreparedEvent event) {
        apply(event.getEnvironment());
    }

    static void apply(ConfigurableEnvironment environment) {
        Map<String, Object> values = new LinkedHashMap<>();
        if (environment.getProperty("iturtle.infra.message-queue.enabled", Boolean.class, false)) {
            values.putAll(copy(environment, MESSAGE_QUEUE));
            values.put("spring.cloud.aws.sqs.queue-not-found-strategy", "fail");
        }
        if (environment.getProperty("iturtle.infra.redis.enabled", Boolean.class, false)) {
            values.putAll(copy(environment, REDIS));
        }
        if (!values.isEmpty()) {
            environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, values));
        }
    }

    private static Map<String, Object> copy(ConfigurableEnvironment environment, Map<String, String> keys) {
        Map<String, Object> copied = new HashMap<>();
        keys.forEach((from, to) -> {
            String value = environment.getProperty(from);
            if (StringUtils.hasText(value)) {
                copied.put(to, value);
            }
        });
        return copied;
    }
}
