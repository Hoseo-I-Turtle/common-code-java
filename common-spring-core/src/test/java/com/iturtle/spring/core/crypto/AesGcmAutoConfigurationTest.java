package com.iturtle.spring.core.crypto;

import com.iturtle.core.crypto.AesGcmProviders;
import java.util.Arrays;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AesGcmAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AesGcmAutoConfiguration.class));

    @Test
    void registersNamedProviders() {
        runner.withPropertyValues(
                        "iturtle.crypto.enabled=true",
                        "iturtle.crypto.keys.verification.key=" + base64Key((byte) 7),
                        "iturtle.crypto.keys.verification.key-version=2",
                        "iturtle.crypto.keys.provision.key=" + base64Key((byte) 13))
                .run(context -> {
                    assertThat(context).hasSingleBean(AesGcmProviders.class);
                    var providers = context.getBean(AesGcmProviders.class);
                    var verification = providers.get("verification");
                    var provision = providers.get("provision");
                    String ciphertext = verification.encrypt("123456");

                    assertThat(verification.keyVersion()).isEqualTo(2);
                    assertThat(provision.keyVersion()).isEqualTo(1);
                    assertThat(verification.decrypt(ciphertext, 2)).isEqualTo("123456");
                    assertThatThrownBy(() -> verification.decrypt(ciphertext, 1)).isInstanceOf(IllegalStateException.class);
                    assertThatThrownBy(() -> provision.decrypt(ciphertext, 1)).isInstanceOf(IllegalStateException.class);
                    assertThatThrownBy(() -> providers.get("other")).isInstanceOf(IllegalArgumentException.class);
                });
    }

    @Test
    void leavesEncryptionDisabledByDefault() {
        runner.run(context -> assertThat(context).doesNotHaveBean(AesGcmProviders.class));
    }

    @Test
    void rejectsAnInvalidConfiguredKey() {
        runner.withPropertyValues("iturtle.crypto.enabled=true", "iturtle.crypto.keys.provision.key=AA==")
                .run(context -> assertThat(context).getFailure().hasRootCauseInstanceOf(IllegalArgumentException.class)
                        .hasStackTraceContaining("iturtle.crypto.keys.provision"));
    }

    private static String base64Key(byte value) {
        byte[] key = new byte[32];
        Arrays.fill(key, value);
        return Base64.getEncoder().encodeToString(key);
    }
}
