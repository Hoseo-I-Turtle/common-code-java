package com.iturtle.infra.sms;

import static org.assertj.core.api.Assertions.assertThat;

import com.iturtle.infra.autoconfigure.SmsAutoConfiguration;
import com.iturtle.infra.sms.aligo.AligoSmsGateway;
import com.iturtle.infra.sms.core.DisabledSmsSender;
import com.iturtle.infra.sms.core.RoutingSmsSender;
import com.iturtle.infra.sms.phone.PhoneNumber;
import com.iturtle.infra.sms.solapi.SolapiSmsGateway;
import com.iturtle.infra.sms.test.TestSmsGateway;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * 문자 자동 설정의 등록 조건을 검증한다. test-bean 이 켜져 있으면 실제 업체가 절대 만들어지지 않아야 한다.
 */
class SmsAutoConfigurationTest {

    private static final String[] ALIGO = {
            "iturtle.infra.sms.providers.aligo.enabled=true",
            "iturtle.infra.sms.providers.aligo.api-key=k",
            "iturtle.infra.sms.providers.aligo.user-id=u",
            "iturtle.infra.sms.providers.aligo.sender=0215880000",
            "iturtle.infra.sms.routes.default=aligo"
    };

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(SmsAutoConfiguration.class));

    private final SmsMessage message = SmsMessage.builder()
            .to(PhoneNumber.builder().e164("+821012345678").regionCode("KR").callingCode(82).build())
            .body("hello")
            .build();

    @Test
    void disabledByDefault() {
        runner.run(context -> {
            assertThat(context).getBean(SmsSender.class).isInstanceOf(DisabledSmsSender.class);
            assertThat(context).doesNotHaveBean(TestSmsGateway.class);
        });
    }

    @Test
    void disabledSendsNothing() {
        runner.withPropertyValues("iturtle.infra.sms.enabled=false")
                .run(context -> {
                    assertThat(context).getBean(SmsSender.class).isInstanceOf(DisabledSmsSender.class);
                    assertThat(context.getBean(SmsSender.class).send(message).reason())
                            .isEqualTo(SmsFailureReason.SMS_DISABLED);
                });
    }

    @Test
    void testBeanIsDefaultAndOnlyLogs() {
        runner.withPropertyValues("iturtle.infra.sms.enabled=true")
                .withPropertyValues(ALIGO)
                .run(context -> {
                    assertThat(context).getBean(SmsSender.class).isInstanceOf(RoutingSmsSender.class);
                    assertThat(context).hasSingleBean(TestSmsGateway.class);
                    assertThat(context).doesNotHaveBean(AligoSmsGateway.class);

                    SmsSendResult result = context.getBean(SmsSender.class).send(message);

                    assertThat(result.isAccepted()).isTrue();
                    assertThat(result.provider()).isEqualTo(SmsProvider.TEST);
                    assertThat(context.getBean(TestSmsGateway.class).sent()).containsExactly(message);
                });
    }

    @Test
    void realProviderWhenTestBeanOff() {
        runner.withPropertyValues("iturtle.infra.sms.enabled=true", "iturtle.infra.sms.test-bean=false")
                .withPropertyValues(ALIGO)
                .run(context -> {
                    assertThat(context).hasSingleBean(AligoSmsGateway.class);
                    assertThat(context).doesNotHaveBean(TestSmsGateway.class);
                });
    }

    @Test
    void solapiWhenEnabled() {
        runner.withPropertyValues("iturtle.infra.sms.enabled=true", "iturtle.infra.sms.test-bean=false",
                        "iturtle.infra.sms.providers.solapi.enabled=true",
                        "iturtle.infra.sms.providers.solapi.api-key=k",
                        "iturtle.infra.sms.providers.solapi.api-secret=s",
                        "iturtle.infra.sms.providers.solapi.sender=0215880000",
                        "iturtle.infra.sms.routes.default=solapi")
                .run(context -> {
                    assertThat(context).hasSingleBean(SolapiSmsGateway.class);
                    assertThat(context).doesNotHaveBean(AligoSmsGateway.class);
                });
    }

    @Test
    void failsToStartWhenRouteNamesMissingProvider() {
        runner.withPropertyValues("iturtle.infra.sms.enabled=true", "iturtle.infra.sms.test-bean=false",
                        "iturtle.infra.sms.routes.default=aligo")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void serviceBeanUsed() {
        SmsSender custom = msg -> SmsSendResult.accepted(SmsProvider.TEST, "1");
        runner.withBean(SmsSender.class, () -> custom)
                .withPropertyValues("iturtle.infra.sms.enabled=true")
                .run(context -> assertThat(context).getBean(SmsSender.class).isSameAs(custom));
    }
}
