package com.iturtle.infra.sms.spi;

import lombok.Builder;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 업체가 할 수 있는 것.
 *
 * @param countries 보낼 수 있는 국가(ISO 3166-1 alpha-2, 대문자). 비어 있으면 제한이 없다
 */
@Builder
public record SmsCapabilities(Set<String> countries) {

    public SmsCapabilities {
        countries = countries == null
                ? Set.of()
                : countries.stream()
                        .map(country -> country.toUpperCase(Locale.ROOT))
                        .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * 국가에 제한이 없다.
     */
    public static SmsCapabilities anywhere() {
        return SmsCapabilities.builder().countries(Set.of()).build();
    }

    public static SmsCapabilities only(String... countries) {
        return SmsCapabilities.builder().countries(Set.of(countries)).build();
    }

    public boolean supports(String regionCode) {
        return countries.isEmpty() || countries.contains(regionCode);
    }
}
