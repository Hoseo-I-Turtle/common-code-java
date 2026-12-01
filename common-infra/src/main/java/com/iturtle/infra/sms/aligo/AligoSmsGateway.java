package com.iturtle.infra.sms.aligo;

import com.iturtle.infra.sms.SmsFailureReason;
import com.iturtle.infra.sms.SmsMessage;
import com.iturtle.infra.sms.SmsProvider;
import com.iturtle.infra.sms.SmsSendResult;
import com.iturtle.infra.sms.phone.PhoneNumber;
import com.iturtle.infra.sms.spi.SmsCapabilities;
import com.iturtle.infra.sms.spi.SmsGateway;
import java.net.ConnectException;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.nio.charset.Charset;
import java.time.Duration;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * 알리고(apis.aligo.in) 단건 발송. 국내 번호만 보낸다.
 * <p>
 * 알리고는 실패도 HTTP 200 으로 주고 {@code result_code} 가 음수다(예: -101 인증오류). 이것은 받지 않았음이 확실해
 * {@code PROVIDER_REJECTED} 다. 응답을 읽지 못한 타임아웃은 받았는지 알 수 없어 {@code UNKNOWN} 이다.
 */
public class AligoSmsGateway implements SmsGateway {

    private static final Logger log = LoggerFactory.getLogger(AligoSmsGateway.class);

    private static final String SEND_PATH = "/send/";
    private static final int SUCCESS = 1;
    private static final int TOO_MANY_REQUESTS = 429;

    /**
     * 통신사 문자는 EUC-KR 로 센다. 90바이트를 넘으면 장문(LMS)이다.
     */
    private static final Charset CARRIER_CHARSET = Charset.forName("EUC-KR");
    private static final int SMS_MAX_BYTES = 90;

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    private final AligoSmsProperties properties;
    private final RestClient restClient;

    public AligoSmsGateway(AligoSmsProperties properties) {
        this(properties, RestClient.builder().requestFactory(requestFactory()));
    }

    /**
     * 테스트가 가짜 서버를 붙일 수 있게 RestClient.Builder 를 받는다.
     */
    public AligoSmsGateway(AligoSmsProperties properties, RestClient.Builder builder) {
        properties.requireComplete();
        this.properties = properties;
        this.restClient = builder.baseUrl(properties.baseUrl()).build();
    }

    @Override
    public SmsProvider provider() {
        return SmsProvider.ALIGO;
    }

    @Override
    public SmsCapabilities capabilities() {
        return SmsCapabilities.only("KR");
    }

    @Override
    public SmsSendResult send(SmsMessage message) {
        try {
            Map<?, ?> response = restClient.post()
                    .uri(SEND_PATH)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form(message))
                    .retrieve()
                    .body(Map.class);

            return toResult(response, message);
        } catch (RestClientResponseException e) {
            return failed(httpReason(e.getStatusCode().value()), "status=" + e.getStatusCode().value(), message);
        } catch (ResourceAccessException e) {
            return failed(accessReason(e), "type=" + e.getClass().getSimpleName(), message);
        } catch (RuntimeException e) {
            return failed(SmsFailureReason.UNKNOWN, "type=" + e.getClass().getSimpleName(), message);
        }
    }

    private MultiValueMap<String, String> form(SmsMessage message) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("key", properties.apiKey());
        form.add("user_id", properties.userId());
        form.add("sender", properties.sender());
        form.add("receiver", domestic(message.to()));
        form.add("msg", message.body());
        form.add("msg_type", message.body().getBytes(CARRIER_CHARSET).length > SMS_MAX_BYTES ? "LMS" : "SMS");

        if (properties.testMode()) {
            form.add("testmode_yn", "Y");
        }

        return form;
    }

    /**
     * 알리고는 국내 번호 형식만 받는다. +821012345678 → 01012345678
     */
    static String domestic(PhoneNumber to) {
        String countryPrefix = "+" + to.callingCode();

        return "0" + to.e164().substring(countryPrefix.length());
    }

    private SmsSendResult toResult(Map<?, ?> response, SmsMessage message) {
        if (response == null) {
            return failed(SmsFailureReason.UNKNOWN, "응답 본문 없음", message);
        }

        Integer resultCode = intValue(response.get("result_code"));

        if (resultCode == null) {
            return failed(SmsFailureReason.UNKNOWN, "result_code 없음", message);
        }

        if (resultCode < 0) {
            return failed(SmsFailureReason.PROVIDER_REJECTED,
                    "result_code=" + resultCode + ", message=" + response.get("message"), message);
        }

        Integer successCount = intValue(response.get("success_cnt"));

        if (resultCode != SUCCESS || successCount == null || successCount < 1) {
            return failed(SmsFailureReason.PROVIDER_REJECTED,
                    "result_code=" + resultCode + ", success_cnt=" + successCount + ", message=" + response.get("message"),
                    message);
        }

        String msgId = String.valueOf(response.get("msg_id"));
        log.info("[문자:aligo] 접수됐다. {} msgId={}, testMode={}", message, msgId, properties.testMode());

        return SmsSendResult.accepted(SmsProvider.ALIGO, msgId);
    }

    private SmsSendResult failed(SmsFailureReason reason, String detail, SmsMessage message) {
        log.warn("[문자:aligo] 접수되지 않았다. {} reason={}, {}", message, reason, detail);

        return SmsSendResult.failed(SmsProvider.ALIGO, reason);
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

    /**
     * 알리고는 숫자를 숫자로도 문자열로도 준다.
     */
    private static Integer intValue(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }

        if (value instanceof String text) {
            try {
                return Integer.valueOf(text.strip());
            } catch (NumberFormatException e) {
                return null;
            }
        }

        return null;
    }

    private static JdkClientHttpRequestFactory requestFactory() {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(READ_TIMEOUT);

        return factory;
    }
}
