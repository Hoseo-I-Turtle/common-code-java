package com.iturtle.infra.sms.solapi;

import com.iturtle.infra.sms.SmsFailureReason;
import com.iturtle.infra.sms.SmsMessage;
import com.iturtle.infra.sms.SmsProvider;
import com.iturtle.infra.sms.SmsSendResult;
import com.iturtle.infra.sms.spi.SmsCapabilities;
import com.iturtle.infra.sms.spi.SmsGateway;
import java.net.ConnectException;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * 솔라피(api.solapi.com) 단건 발송. 국내 번호만 보낸다. 단문 · 장문은 솔라피가 본문 길이로 고른다.
 * <p>
 * 요청 · 응답은 JSON 이라 서비스의 Jackson 을 쓴다(웹 서비스면 이미 있다). 인증은 HMAC-SHA256 서명 헤더다.
 * 접수 거절은 4xx 와 {@code errorCode}(예: InvalidApiKey) 또는 200 의 {@code failedMessageList} 로 온다 — 둘 다
 * 받지 않았음이 확실해 {@code PROVIDER_REJECTED} 다. 응답을 읽지 못한 타임아웃은 {@code UNKNOWN} 이다.
 */
public class SolapiSmsGateway implements SmsGateway {

    private static final Logger log = LoggerFactory.getLogger(SolapiSmsGateway.class);

    private static final String SEND_PATH = "/messages/v4/send-many/fast";
    private static final String HMAC = "HmacSHA256";
    private static final int SALT_BYTES = 16;
    private static final int TOO_MANY_REQUESTS = 429;

    /**
     * 솔라피는 서명한 시각이 너무 어긋나면 거절한다. 초 단위 ISO-8601 로 보낸다(예: 2026-12-01T07:16:15Z).
     */
    private static final DateTimeFormatter DATE = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    private final SolapiSmsProperties properties;
    private final RestClient restClient;
    private final SecureRandom random = new SecureRandom();

    public SolapiSmsGateway(SolapiSmsProperties properties) {
        this(properties, RestClient.builder().requestFactory(requestFactory()));
    }

    /**
     * 테스트가 가짜 서버를 붙일 수 있게 RestClient.Builder 를 받는다.
     */
    public SolapiSmsGateway(SolapiSmsProperties properties, RestClient.Builder builder) {
        properties.requireComplete();
        this.properties = properties;
        this.restClient = builder.baseUrl(properties.baseUrl()).build();
    }

    @Override
    public SmsProvider provider() {
        return SmsProvider.SOLAPI;
    }

    @Override
    public SmsCapabilities capabilities() {
        return SmsCapabilities.only("KR");
    }

    @Override
    public SmsSendResult send(SmsMessage message) {
        Map<String, Object> request = Map.of(
                "messages", List.of(Map.of(
                        "to", message.to().domestic(),
                        "from", properties.sender(),
                        "text", message.body())),
                "showMessageList", true);

        try {
            Map<?, ?> response = restClient.post()
                    .uri(SEND_PATH)
                    .header(HttpHeaders.AUTHORIZATION, authorization())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(Map.class);

            return toResult(response, message);
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            return failed(httpReason(status), "status=" + status + ", response=" + e.getResponseBodyAsString(), message);
        } catch (ResourceAccessException e) {
            return failed(accessReason(e), "type=" + e.getClass().getSimpleName(), message);
        } catch (RuntimeException e) {
            return failed(SmsFailureReason.UNKNOWN, "type=" + e.getClass().getSimpleName(), message);
        }
    }

    /**
     * {@code HMAC-SHA256 apiKey=..., date=..., salt=..., signature=hex(HMAC(secret, date + salt))}
     */
    String authorization() {
        String date = DATE.format(OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.SECONDS));
        byte[] saltBytes = new byte[SALT_BYTES];
        random.nextBytes(saltBytes);
        String salt = HexFormat.of().formatHex(saltBytes);

        return "HMAC-SHA256 apiKey=" + properties.apiKey() + ", date=" + date + ", salt=" + salt
                + ", signature=" + sign(properties.apiSecret(), date + salt);
    }

    static String sign(String secret, String data) {
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC));

            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 을 쓸 수 없습니다.", e);
        }
    }

    private SmsSendResult toResult(Map<?, ?> response, SmsMessage message) {
        if (response == null) {
            return failed(SmsFailureReason.UNKNOWN, "응답 본문 없음", message);
        }

        if (response.get("failedMessageList") instanceof List<?> failed && !failed.isEmpty()) {
            // 실패 항목에는 받는 번호(to)가 그대로 들어 있어 상태만 남긴다
            Map<?, ?> first = failed.get(0) instanceof Map<?, ?> item ? item : Map.of();
            return failed(SmsFailureReason.PROVIDER_REJECTED,
                    "statusCode=" + first.get("statusCode") + ", statusMessage=" + first.get("statusMessage"), message);
        }

        Object registeredSuccess = path(response, "groupInfo", "count", "registeredSuccess");

        if (!(registeredSuccess instanceof Number count) || count.intValue() < 1) {
            return failed(SmsFailureReason.UNKNOWN, "registeredSuccess=" + registeredSuccess, message);
        }

        Object messageId = response.get("messageList") instanceof List<?> list && !list.isEmpty()
                && list.get(0) instanceof Map<?, ?> first
                ? first.get("messageId")
                : path(response, "groupInfo", "groupId");
        log.info("[문자:solapi] 접수됐다. {} messageId={}", message, messageId);

        return SmsSendResult.accepted(SmsProvider.SOLAPI, String.valueOf(messageId));
    }

    private static Object path(Map<?, ?> map, String... keys) {
        Object current = map;

        for (String key : keys) {
            if (!(current instanceof Map<?, ?> node)) {
                return null;
            }
            current = node.get(key);
        }

        return current;
    }

    private SmsSendResult failed(SmsFailureReason reason, String detail, SmsMessage message) {
        log.warn("[문자:solapi] 접수되지 않았다. {} reason={}, {}", message, reason, detail);

        return SmsSendResult.failed(SmsProvider.SOLAPI, reason);
    }

    private static SmsFailureReason httpReason(int status) {
        if (status == TOO_MANY_REQUESTS) {
            return SmsFailureReason.PROVIDER_THROTTLED;
        }

        return status >= 500 ? SmsFailureReason.PROVIDER_UNAVAILABLE : SmsFailureReason.PROVIDER_REJECTED;
    }

    /**
     * 연결조차 못 했으면 받지 않았음이 확실하다. 연결한 뒤 응답을 못 받았으면(읽기 타임아웃) 받았는지 알 수 없다.
     */
    private static SmsFailureReason accessReason(ResourceAccessException e) {
        for (Throwable cause = e.getCause(); cause != null; cause = cause.getCause()) {
            if (cause instanceof ConnectException
                    || cause instanceof HttpConnectTimeoutException
                    || cause instanceof UnknownHostException) {
                return SmsFailureReason.PROVIDER_UNAVAILABLE;
            }
        }

        return SmsFailureReason.UNKNOWN;
    }

    private static JdkClientHttpRequestFactory requestFactory() {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(READ_TIMEOUT);

        return factory;
    }
}
