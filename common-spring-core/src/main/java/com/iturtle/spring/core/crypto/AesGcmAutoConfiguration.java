package com.iturtle.spring.core.crypto;

import com.iturtle.core.crypto.AesGcmProvider;
import com.iturtle.core.crypto.AesGcmProviders;
import com.iturtle.core.exception.InvalidConfigurationException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
@ConditionalOnProperty(prefix = "iturtle.crypto", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(AesGcmProperties.class)
public class AesGcmAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public AesGcmProviders aesGcmProviders(AesGcmProperties properties) {
        Map<String, AesGcmProvider> providers = new LinkedHashMap<>();
        properties.getKeys().forEach((name, settings) -> {
            if (!settings.getKey().isBlank()) {
                try {
                    byte[] key = Base64.getDecoder().decode(settings.getKey());
                    providers.put(name, new AesGcmProvider(key, settings.getKeyVersion()));
                } catch (IllegalArgumentException e) {
                    throw new InvalidConfigurationException("AES-GCM 키 또는 버전 설정이 올바르지 않습니다. "
                            + "iturtle.crypto.keys." + name, e);
                }
            }
        });
        return new AesGcmProviders(providers);
    }
}
