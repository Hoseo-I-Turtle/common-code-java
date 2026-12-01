package com.iturtle.infra.sms.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.iturtle.core.exception.InvalidConfigurationException;
import com.iturtle.infra.sms.SmsFailureReason;
import com.iturtle.infra.sms.SmsMessage;
import com.iturtle.infra.sms.SmsProperties;
import com.iturtle.infra.sms.SmsProvider;
import com.iturtle.infra.sms.phone.InvalidPhoneNumberException;
import com.iturtle.infra.sms.phone.PhoneNumber;
import com.iturtle.infra.sms.phone.PhoneNumberParser;
import com.iturtle.infra.sms.test.TestSmsGateway;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * 업체 찾기(common-core StrategyRegistry)와 설정 오류, 전환 규칙을 검증한다.
 */
class RoutingSmsSenderTest {

    private static SmsProperties routes(boolean fallback, SmsProvider... providers) {
        return new SmsProperties(true, false, null, fallback, Map.of("default", List.of(providers)));
    }

    private final SmsMessage message = SmsMessage.builder()
            .to(new PhoneNumberParser().parse("01012345678", "KR"))
            .body("hello")
            .build();

    @Test
    void duplicateGatewayIdFailsAtStartup() {
        assertThatThrownBy(() -> new RoutingSmsSender(routes(false, SmsProvider.TEST),
                List.of(new TestSmsGateway(), new TestSmsGateway())))
                .isInstanceOf(InvalidConfigurationException.class);
    }

    @Test
    void unknownRouteFailsAtStartup() {
        assertThatThrownBy(() -> new RoutingSmsSender(routes(false, SmsProvider.ALIGO), List.of(new TestSmsGateway())))
                .isInstanceOf(InvalidConfigurationException.class)
                .hasMessageContaining("ALIGO");
    }

    @Test
    void fallsBackOnlyWhenSurelyNotAccepted() {
        TestSmsGateway first = new TestSmsGateway();
        RoutingSmsSender sender = new RoutingSmsSender(routes(true, SmsProvider.TEST, SmsProvider.TEST), List.of(first));

        first.failNextWith(SmsFailureReason.UNKNOWN);

        assertThat(sender.send(message).reason()).isEqualTo(SmsFailureReason.UNKNOWN);
        assertThat(first.sent()).isEmpty();

        first.failNextWith(SmsFailureReason.PROVIDER_REJECTED);

        assertThat(sender.send(message).isAccepted()).isTrue();
        assertThat(first.sent()).containsExactly(message);
    }

    @Test
    void phoneNumberIsMaskedAndBadInputIsInvalidInput() {
        PhoneNumber to = message.to();

        assertThat(to.toString()).isEqualTo("+********5678").doesNotContain("1234");
        assertThatThrownBy(() -> new PhoneNumberParser().parse("12", "KR"))
                .isInstanceOf(InvalidPhoneNumberException.class)
                .extracting("errorCode").hasToString("INVALID_INPUT");
    }
}
