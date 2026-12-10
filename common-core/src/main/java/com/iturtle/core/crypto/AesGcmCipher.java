package com.iturtle.core.crypto;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** UTF-8 문자열을 AES-256-GCM으로 암복호화한다. 암호문은 Base64로 인코딩한 IV, 암호문, 인증 태그다. */
public final class AesGcmCipher {

    private static final int KEY_BYTES = 32;
    private static final int IV_BYTES = 12;
    private static final int TAG_BYTES = 16;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SecretKey key;

    public AesGcmCipher(byte[] key) {
        if (key.length != KEY_BYTES) {
            throw new IllegalArgumentException("AES-256 암호화 키는 32바이트여야 합니다.");
        }
        this.key = new SecretKeySpec(key, "AES");
    }

    public String encrypt(String plaintext) {
        byte[] iv = new byte[IV_BYTES];
        RANDOM.nextBytes(iv);
        try {
            Cipher cipher = createCipher(Cipher.ENCRYPT_MODE, new GCMParameterSpec(TAG_BYTES * Byte.SIZE, iv));
            byte[] sealed = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] packed = ByteBuffer.allocate(IV_BYTES + sealed.length).put(iv).put(sealed).array();
            return Base64.getEncoder().encodeToString(packed);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("문자열을 암호화하지 못했습니다.", e);
        }
    }

    public String decrypt(String ciphertext) {
        byte[] packed = Base64.getDecoder().decode(ciphertext);
        if (packed.length < IV_BYTES + TAG_BYTES) {
            throw new IllegalArgumentException("AES-GCM 암호문이 너무 짧습니다.");
        }

        try {
            GCMParameterSpec parameters = new GCMParameterSpec(TAG_BYTES * Byte.SIZE, packed, 0, IV_BYTES);
            Cipher cipher = createCipher(Cipher.DECRYPT_MODE, parameters);
            byte[] plaintext = cipher.doFinal(packed, IV_BYTES, packed.length - IV_BYTES);
            return new String(plaintext, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("문자열을 복호화하지 못했습니다.", e);
        }
    }

    private Cipher createCipher(int mode, GCMParameterSpec parameters) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, key, parameters);
        return cipher;
    }
}
