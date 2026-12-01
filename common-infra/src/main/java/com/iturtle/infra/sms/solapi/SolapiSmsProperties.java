package com.iturtle.infra.sms.solapi;

import com.iturtle.core.exception.InvalidConfigurationException;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 솔라피 문자 설정. iturtle.infra.sms.test-bean=false 이고 enabled=true 일 때만 업체가 등록된다.
 * <pre>
 * iturtle.infra.sms.providers.solapi:
 *   enabled: true
 *   api-key: ${SOLAPI_API_KEY}
 *   api-secret: ${SOLAPI_API_SECRET}
 *   sender: ${SOLAPI_SENDER}      # 솔라피 콘솔에 미리 등록한 발신번호
 * </pre>
 *
 * @param baseUrl 비우면 https://api.solapi.com. 테스트에서 가짜 서버로 바꿀 때만 쓴다
 */
@ConfigurationProperties(prefix = "iturtle.infra.sms.providers.solapi")
public record SolapiSmsProperties(
        Boolean enabled,
        String apiKey,
        String apiSecret,
        String sender,
        String baseUrl
) {

    public static final String DEFAULT_BASE_URL = "https://api.solapi.com";

    /**
     * 빠진 on/off 는 false 다.
     */
    public SolapiSmsProperties {
        enabled = Boolean.TRUE.equals(enabled);
        baseUrl = baseUrl == null || baseUrl.isBlank() ? DEFAULT_BASE_URL : baseUrl.strip();
    }

    /**
     * 켰는데 키가 빠졌으면 기동에서 막는다. 운영 중 첫 문자에서야 알게 되지 않게 한다.
     */
    public void requireComplete() {
        if (isBlank(apiKey) || isBlank(apiSecret) || isBlank(sender)) {
            throw new InvalidConfigurationException(
                    "iturtle.infra.sms.providers.solapi 의 api-key · api-secret · sender 를 모두 설정해야 합니다.");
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
        return "SolapiSmsProperties[enabled=" + enabled + ", baseUrl=" + baseUrl + "]";
    }
}
