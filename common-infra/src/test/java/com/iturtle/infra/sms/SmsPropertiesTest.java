package com.iturtle.infra.sms;

import static org.assertj.core.api.Assertions.assertThat;

import com.iturtle.infra.sms.aligo.AligoSmsProperties;
import org.junit.jupiter.api.Test;

/**
 * 설정에서 빠진 on/off 는 test-bean 만 true, 나머지는 false 다.
 */
class SmsPropertiesTest {

    @Test
    void missingSwitchesAreOffExceptTestBean() {
        SmsProperties properties = new SmsProperties(null, null, null, null, null);

        assertThat(properties.enabled()).isFalse();
        assertThat(properties.isTestBean()).isTrue();
        assertThat(properties.fallbackEnabled()).isFalse();
        assertThat(properties.allowedCountries()).containsExactly("KR");
    }

    @Test
    void missingAligoSwitchesAreOff() {
        AligoSmsProperties properties = new AligoSmsProperties(null, "k", "u", "02", null, null);

        assertThat(properties.enabled()).isFalse();
        assertThat(properties.testMode()).isFalse();
        assertThat(properties.baseUrl()).isEqualTo(AligoSmsProperties.DEFAULT_BASE_URL);
    }
}
