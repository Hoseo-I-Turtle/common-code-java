package com.iturtle.core.crypto;

import java.util.Map;

/** 서비스 설정에 등록된 이름으로 AES-GCM 키를 선택한다. */
public final class AesGcmProviders {

    private final Map<String, AesGcmProvider> providers;

    public AesGcmProviders(Map<String, AesGcmProvider> providers) {
        this.providers = Map.copyOf(providers);
    }

    public AesGcmProvider get(String name) {
        AesGcmProvider provider = providers.get(name);
        if (provider == null) {
            throw new IllegalArgumentException("AES-GCM 키가 등록되지 않았습니다. name=" + name);
        }
        return provider;
    }
}
