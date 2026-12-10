package com.iturtle.core.crypto;

import java.util.Arrays;
import java.util.Base64;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AesGcmCipherTest {

    private static final String LEGACY_CIPHERTEXT = "FxcXFxcXFxcXFxcXML+rlGLzHo+QQUgAHYxoRdbN9hPjWw==";

    private final AesGcmCipher cipher = new AesGcmCipher(key((byte) 41));

    @Test
    void encryptsUtf8WithAFreshIv() {
        String original = "인증번호 012345";
        String first = cipher.encrypt(original);
        String second = cipher.encrypt(original);

        assertNotEquals(first, second);
        assertEquals(original, cipher.decrypt(first));
        assertEquals(original, cipher.decrypt(second));
        assertEquals("", cipher.decrypt(cipher.encrypt("")));
    }

    @Test
    void decryptsPreviouslyPackedCiphertext() {
        assertEquals("123456", cipher.decrypt(LEGACY_CIPHERTEXT));
    }

    @Test
    void rejectsWrongKeysAndChangedCiphertext() {
        var otherCipher = new AesGcmCipher(key((byte) 42));
        byte[] packed = Base64.getDecoder().decode(LEGACY_CIPHERTEXT);
        packed[packed.length - 1] ^= 1;
        String changed = Base64.getEncoder().encodeToString(packed);

        assertThrows(IllegalStateException.class, () -> otherCipher.decrypt(LEGACY_CIPHERTEXT));
        assertThrows(IllegalStateException.class, () -> cipher.decrypt(changed));
    }

    @Test
    void rejectsInvalidKeyLengthAndTruncatedCiphertext() {
        assertThrows(IllegalArgumentException.class, () -> new AesGcmCipher(new byte[16]));
        assertThrows(IllegalArgumentException.class, () -> cipher.decrypt("AA=="));
    }

    private static byte[] key(byte value) {
        byte[] bytes = new byte[32];
        Arrays.fill(bytes, value);
        return bytes;
    }
}
