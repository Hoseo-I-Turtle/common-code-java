package com.iturtle.spring.security.autoconfigure;

import com.iturtle.spring.security.crypto.AesGcmProperties;
import com.iturtle.spring.security.crypto.AesGcmProviders;
import com.iturtle.spring.security.jwt.JwtProperties;
import com.iturtle.spring.security.jwt.JwtProviders;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/** 활성화된 JWT와 AES-GCM 설정을 각각 이름별 제공자 빈으로 등록한다. */
@AutoConfiguration
@EnableConfigurationProperties({JwtProperties.class, AesGcmProperties.class})
public class CommonSecurityAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "iturtle.security.jwt", name = "enabled", havingValue = "true")
    public JwtProviders jwtProviders(JwtProperties properties) {
        return new JwtProviders(properties);
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "iturtle.security.crypto", name = "enabled", havingValue = "true")
    public AesGcmProviders aesGcmProviders(AesGcmProperties properties) {
        return new AesGcmProviders(properties);
    }
}
