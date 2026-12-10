package com.iturtle.spring.security.crypto;

import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 이름별 AES-256-GCM 키와 키 버전을 설정한다. */
@Getter
@Setter
@ConfigurationProperties(prefix = "iturtle.security.crypto")
public class AesGcmProperties {

    private boolean enabled;
    private Map<String, Key> keys = new LinkedHashMap<>();

    @Getter
    @Setter
    public static class Key {
        /** Base64로 인코딩한 32바이트 키. */
        private String key = "";
        private int keyVersion = 1;
    }
}
