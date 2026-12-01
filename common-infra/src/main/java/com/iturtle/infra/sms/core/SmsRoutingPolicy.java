package com.iturtle.infra.sms.core;

import com.iturtle.infra.sms.SmsProperties;
import com.iturtle.infra.sms.SmsProvider;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 국가 → 업체 목록. 어느 업체로 보낼지는 코드가 아니라 설정(iturtle.infra.sms.routes)이 정한다.
 */
class SmsRoutingPolicy {

    private final Set<String> allowedCountries;
    private final Map<String, List<SmsProvider>> routes;

    SmsRoutingPolicy(SmsProperties properties) {
        this.allowedCountries = properties.allowedCountries();
        this.routes = properties.routes();
    }

    boolean isAllowed(String regionCode) {
        return allowedCountries.contains(regionCode);
    }

    /**
     * 그 국가의 규칙이 있으면 그것을, 없으면 기본 규칙을 돌려준다. 앞이 우선이다.
     */
    List<SmsProvider> providersFor(String regionCode) {
        List<SmsProvider> specific = routes.get(regionCode);

        if (specific != null) {
            return specific;
        }

        return routes.getOrDefault(SmsProperties.DEFAULT_ROUTE, List.of());
    }

    /**
     * 규칙에 적힌 모든 업체. 기동 때 등록된 업체와 맞춰 보는 데 쓴다.
     */
    Set<SmsProvider> referencedProviders() {
        return routes.values().stream()
                .flatMap(List::stream)
                .collect(Collectors.toUnmodifiableSet());
    }
}
