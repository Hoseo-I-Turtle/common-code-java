package com.iturtle.integration.security;

import com.iturtle.core.exception.InvalidConfigurationException;
import com.iturtle.spring.security.autoconfigure.CommonSecurityAutoConfiguration;
import com.iturtle.spring.security.crypto.AesGcmProviders;
import com.iturtle.spring.security.jwt.JwtProviders;
import java.util.Arrays;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AesGcmAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(CommonSecurityAutoConfiguration.class));

    @Test
    void registersNamedProvidersIndependentlyOfJwt() {
        runner.withPropertyValues(
                        "iturtle.security.crypto.enabled=true",
                        "iturtle.security.crypto.keys.verification.key=" + base64Key((byte) 7),
                        "iturtle.security.crypto.keys.verification.key-version=2",
                        "iturtle.security.crypto.keys.provision.key=" + base64Key((byte) 13))
                .run(context -> {
                    assertThat(context).hasSingleBean(AesGcmProviders.class).doesNotHaveBean(JwtProviders.class);
                    var providers = context.getBean(AesGcmProviders.class);
                    var verification = providers.get("verification");
                    var provision = providers.get("provision");
                    String ciphertext = verification.encrypt("123456");

                    assertThat(verification.keyVersion()).isEqualTo(2);
                    assertThat(provision.keyVersion()).isEqualTo(1);
                    assertThat(verification.decrypt(ciphertext, 2)).isEqualTo("123456");
                    assertThatThrownBy(() -> verification.decrypt(ciphertext, 1)).isInstanceOf(IllegalStateException.class);
                    assertThatThrownBy(() -> provision.decrypt(ciphertext, 1)).isInstanceOf(IllegalStateException.class);
                    assertThatThrownBy(() -> providers.get("other")).isInstanceOf(InvalidConfigurationException.class);
                });
    }

    @Test
    void leavesEncryptionDisabledByDefault() {
        runner.run(context -> assertThat(context).doesNotHaveBean(AesGcmProviders.class));
    }

    @Test
    void rejectsAnInvalidConfiguredKey() {
        runner.withPropertyValues("iturtle.security.crypto.enabled=true", "iturtle.security.crypto.keys.provision.key=AA==")
                .run(context -> assertThat(context).getFailure().hasRootCauseInstanceOf(IllegalArgumentException.class)
                        .hasStackTraceContaining("iturtle.security.crypto.keys.provision"));
    }

    private static String base64Key(byte value) {
        byte[] key = new byte[32];
        Arrays.fill(key, value);
        return Base64.getEncoder().encodeToString(key);
    }
}
