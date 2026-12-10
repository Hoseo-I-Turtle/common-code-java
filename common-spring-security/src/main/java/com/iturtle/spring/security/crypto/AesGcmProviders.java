package com.iturtle.spring.security.crypto;

import com.iturtle.core.exception.InvalidConfigurationException;
import java.util.LinkedHashMap;
import java.util.Map;

/** 서비스 설정에 등록된 이름으로 AES-GCM 키를 선택한다. */
public final class AesGcmProviders {

    private final Map<String, AesGcmProvider> providers;

    public AesGcmProviders(AesGcmProperties properties) {
        Map<String, AesGcmProvider> configured = new LinkedHashMap<>();
        properties.getKeys().forEach((name, settings) -> {
            if (!settings.getKey().isBlank()) {
                try {
                    configured.put(name, new AesGcmProvider(settings.getKey(), settings.getKeyVersion()));
                } catch (IllegalArgumentException e) {
                    throw new InvalidConfigurationException("AES-GCM 키 또는 버전 설정이 올바르지 않습니다. "
                            + "iturtle.security.crypto.keys." + name, e);
                }
            }
        });
        this.providers = Map.copyOf(configured);
    }

    public AesGcmProvider get(String name) {
        AesGcmProvider provider = providers.get(name);
        if (provider == null) {
            throw new InvalidConfigurationException("AES-GCM 키가 설정되지 않았습니다. iturtle.security.crypto.keys." + name);
        }
        return provider;
    }
}
