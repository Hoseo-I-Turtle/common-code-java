package com.iturtle.infra.sms.aligo;

import com.iturtle.core.exception.InvalidConfigurationException;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 알리고 문자 설정. iturtle.infra.sms.test-bean=false 이고 enabled=true 일 때만 업체가 등록된다.
 * <pre>
 * iturtle.infra.sms.providers.aligo:
 *   enabled: true
 *   api-key: ${ALIGO_API_KEY}
 *   user-id: ${ALIGO_USER_ID}
 *   sender: ${ALIGO_SENDER}       # 알리고 사이트에 미리 등록한 발신번호
 *   test-mode: false              # true 면 알리고가 과금 · 실제 발송만 빼고 똑같이 처리한다(testmode_yn=Y)
 * </pre>
 * 알리고는 등록한 서버 IP 에서 온 요청만 받는다.
 *
 * @param baseUrl 비우면 https://apis.aligo.in. 테스트에서 가짜 서버로 바꿀 때만 쓴다
 */
@ConfigurationProperties(prefix = "iturtle.infra.sms.providers.aligo")
public record AligoSmsProperties(
        Boolean enabled,
        String apiKey,
        String userId,
        String sender,
        Boolean testMode,
        String baseUrl
) {

    public static final String DEFAULT_BASE_URL = "https://apis.aligo.in";

    /**
     * 빠진 on/off 는 false 다.
     */
    public AligoSmsProperties {
        enabled = Boolean.TRUE.equals(enabled);
        testMode = Boolean.TRUE.equals(testMode);
        baseUrl = baseUrl == null || baseUrl.isBlank() ? DEFAULT_BASE_URL : baseUrl.strip();
    }

    /**
     * 켰는데 키가 빠졌으면 기동에서 막는다. 운영 중 첫 문자에서야 알게 되지 않게 한다.
     */
    public void requireComplete() {
        if (isBlank(apiKey) || isBlank(userId) || isBlank(sender)) {
            throw new InvalidConfigurationException(
                    "iturtle.infra.sms.providers.aligo 의 api-key · user-id · sender 를 모두 설정해야 합니다.");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /**
     * 키가 로그에 찍히지 않게 가린다.
     */
    @Override
    public String toString() {
        return "AligoSmsProperties[enabled=" + enabled + ", userId=" + userId + ", testMode=" + testMode
                + ", baseUrl=" + baseUrl + "]";
    }
}
