package com.iturtle.infra.autoconfigure;

import com.iturtle.infra.sms.SmsProperties;
import com.iturtle.infra.sms.SmsProvider;
import com.iturtle.infra.sms.SmsSender;
import com.iturtle.infra.sms.aligo.AligoSmsGateway;
import com.iturtle.infra.sms.aligo.AligoSmsProperties;
import com.iturtle.infra.sms.core.DisabledSmsSender;
import com.iturtle.infra.sms.solapi.SolapiSmsGateway;
import com.iturtle.infra.sms.solapi.SolapiSmsProperties;
import com.iturtle.infra.sms.core.RoutingSmsSender;
import com.iturtle.infra.sms.spi.SmsGateway;
import com.iturtle.infra.sms.test.TestSmsGateway;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 문자 발송. SmsSender 를 등록한다.
 * <ul>
 *     <li>enabled=false(기본): 아무것도 보내지 않는 DisabledSmsSender</li>
 *     <li>enabled=true, test-bean=true(기본): 로그만 남기는 TestSmsGateway 로만 보낸다. 실제 업체 빈은 만들지 않는다</li>
 *     <li>enabled=true, test-bean=false: providers.&lt;업체&gt;.enabled=true 인 업체를 routes 대로 보낸다</li>
 * </ul>
 * 서비스가 SmsSender 빈을 직접 등록하면 그것을 쓴다.
 */
@AutoConfiguration
public class SmsAutoConfiguration {

    private static final Logger log = LoggerFactory.getLogger(SmsAutoConfiguration.class);

    private static final String PREFIX = "iturtle.infra.sms";

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(prefix = PREFIX, name = "enabled", havingValue = "false", matchIfMissing = true)
    static class Disabled {

        @Bean
        @ConditionalOnMissingBean
        SmsSender smsSender() {
            log.info("[문자] iturtle.infra.sms.enabled=false — 문자를 보내지 않는다.");

            return new DisabledSmsSender();
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(prefix = PREFIX, name = "enabled", havingValue = "true")
    @EnableConfigurationProperties(SmsProperties.class)
    static class Enabled {

        @Bean
        @ConditionalOnMissingBean
        SmsSender smsSender(SmsProperties properties, ObjectProvider<SmsGateway> gateways) {
            List<SmsGateway> registered = gateways.orderedStream().toList();

            if (properties.isTestBean()) {
                log.warn("[문자] iturtle.infra.sms.test-bean=true — 실제 문자는 나가지 않고 로그만 남는다.");

                return new RoutingSmsSender(properties.routedOnlyTo(SmsProvider.TEST), registered);
            }

            return new RoutingSmsSender(properties, registered);
        }

        @Bean
        @ConditionalOnProperty(prefix = PREFIX, name = "test-bean", havingValue = "true", matchIfMissing = true)
        TestSmsGateway testSmsGateway() {
            return new TestSmsGateway();
        }

        /**
         * 실제 업체. test-bean=true 면 하나도 만들지 않아, 설정 실수로 문자가 나가지 않는다.
         */
        @Configuration(proxyBeanMethods = false)
        @ConditionalOnProperty(prefix = PREFIX, name = "test-bean", havingValue = "false")
        static class RealProviders {

            @Configuration(proxyBeanMethods = false)
            @ConditionalOnClass(name = "org.springframework.web.client.RestClient")
            @ConditionalOnProperty(prefix = PREFIX + ".providers.aligo", name = "enabled", havingValue = "true")
            @EnableConfigurationProperties(AligoSmsProperties.class)
            static class Aligo {

                @Bean
                @ConditionalOnMissingBean
                AligoSmsGateway aligoSmsGateway(AligoSmsProperties properties) {
                    return new AligoSmsGateway(properties);
                }
            }

            /**
             * 요청 · 응답이 JSON 이라 RestClient 에 Jackson 변환기가 있어야 한다(웹 서비스면 있다).
             */
            @Configuration(proxyBeanMethods = false)
            @ConditionalOnClass(name = "org.springframework.web.client.RestClient")
            @ConditionalOnProperty(prefix = PREFIX + ".providers.solapi", name = "enabled", havingValue = "true")
            @EnableConfigurationProperties(SolapiSmsProperties.class)
            static class Solapi {

                @Bean
                @ConditionalOnMissingBean
                SolapiSmsGateway solapiSmsGateway(SolapiSmsProperties properties) {
                    return new SolapiSmsGateway(properties);
                }
            }
        }
    }
}
