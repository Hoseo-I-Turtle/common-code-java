package com.iturtle.spring.security.crypto;

import com.iturtle.core.crypto.AesGcmCipher;
import java.util.Base64;

/** 한 용도의 AES-GCM 암복호화와 키 버전을 제공한다. */
public final class AesGcmProvider {

    private final AesGcmCipher cipher;
    private final int keyVersion;

    AesGcmProvider(String encodedKey, int keyVersion) {
        if (keyVersion < 1) {
            throw new IllegalArgumentException("AES-GCM 키 버전은 1 이상이어야 합니다.");
        }
        this.cipher = new AesGcmCipher(Base64.getDecoder().decode(encodedKey));
        this.keyVersion = keyVersion;
    }

    public int keyVersion() {
        return keyVersion;
    }

    public String encrypt(String plaintext) {
        return cipher.encrypt(plaintext);
    }

    public String decrypt(String ciphertext, int encryptedKeyVersion) {
        if (encryptedKeyVersion != keyVersion) {
            throw new IllegalStateException("비밀값의 암호화 키 버전이 다릅니다.");
        }
        return cipher.decrypt(ciphertext);
    }
}
