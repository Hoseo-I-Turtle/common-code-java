package com.iturtle.infra.sms;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 문자 발송 설정. 업체 키는 여기가 아니라 업체별 설정(iturtle.infra.sms.providers.&lt;업체&gt;)에 둔다.
 * <pre>
 * iturtle:
 *   infra:
 *     sms:
 *       enabled: true           # 기본 false. false 면 아무것도 보내지 않는다(SMS_DISABLED)
 *       test-bean: true         # 기본 true. 실제 업체 대신 로그만 남기는 테스트 업체로 보낸다. 실제로 보내려면 false
 *       allowed-countries: KR   # 보내도 되는 국가(ISO 3166-1 alpha-2). 출시한 국가만 연다
 *       fallback-enabled: false # 앞 업체가 받지 않았음이 확실한 실패일 때 다음 업체로 넘길지
 *       routes:                 # 국가 → 업체 이름(앞이 우선). default 는 규칙이 없는 국가에 쓴다. test-bean=true 면 무시
 *         default: aligo
 *       providers:
 *         aligo: { ... }        # AligoSmsProperties
 * </pre>
 *
 * @param enabled          false(기본)면 아무것도 보내지 않는다
 * @param testBean         true(기본)면 실제 업체 빈을 만들지 않고 테스트 업체로만 보낸다
 * @param allowedCountries 보내도 되는 국가. 비우면 KR
 * @param fallbackEnabled  앞 업체가 접수하지 않았음이 확실한 실패일 때 다음 업체로 넘길지
 * @param routes           국가 → 업체 이름 목록(앞이 우선). 키 {@value #DEFAULT_ROUTE} 는 규칙이 없는 국가에 쓴다
 */
@ConfigurationProperties(prefix = "iturtle.infra.sms")
public record SmsProperties(
        Boolean enabled,
        Boolean testBean,
        Set<String> allowedCountries,
        Boolean fallbackEnabled,
        Map<String, List<String>> routes
) {

    public static final String DEFAULT_ROUTE = "DEFAULT";

    private static final Set<String> DEFAULT_ALLOWED_COUNTRIES = Set.of("KR");

    /**
     * 설정에서 빠진 값을 채우고 대소문자를 맞춘다. 빠진 on/off 는 test-bean 만 true, 나머지는 false 다. 키를 대문자로 통일해 두면 {@code kr} · {@code KR} 어느 쪽으로 적어도 같다.
     */
    public SmsProperties {
        enabled = Boolean.TRUE.equals(enabled);
        testBean = testBean == null || testBean;
        fallbackEnabled = Boolean.TRUE.equals(fallbackEnabled);

        allowedCountries = allowedCountries == null || allowedCountries.isEmpty()
                ? DEFAULT_ALLOWED_COUNTRIES
                : allowedCountries.stream()
                        .map(country -> country.strip().toUpperCase(Locale.ROOT))
                        .collect(Collectors.toUnmodifiableSet());

        Map<String, List<String>> normalized = new LinkedHashMap<>();

        if (routes != null) {
            routes.forEach((country, gatewayIds) -> normalized.put(
                    country.strip().toUpperCase(Locale.ROOT),
                    gatewayIds == null
                            ? List.of()
                            : gatewayIds.stream()
                                    .map(id -> id.strip().toLowerCase(Locale.ROOT))
                                    .filter(id -> !id.isEmpty())
                                    .toList()));
        }

        routes = Map.copyOf(normalized);
    }

    public boolean isTestBean() {
        return testBean;
    }

    /**
     * 모든 국가를 한 업체로만 보내는 설정. test-bean 일 때 routes 대신 쓴다.
     */
    public SmsProperties routedOnlyTo(String gatewayId) {
        return new SmsProperties(enabled, testBean, allowedCountries, false, Map.of(DEFAULT_ROUTE, List.of(gatewayId)));
    }
}
