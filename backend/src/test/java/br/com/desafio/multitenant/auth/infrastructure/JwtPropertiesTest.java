package br.com.desafio.multitenant.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class JwtPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(JwtPropertiesTest.TestConfiguration.class);

    @Test
    void shouldBindAValidHs256Configuration() {
        contextRunner
                .withPropertyValues(
                        "app.jwt.secret=test-only-secret-with-at-least-32-bytes",
                        "app.jwt.expiration-seconds=3600")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(JwtProperties.class).expirationSeconds()).isEqualTo(3600);
                });
    }

    @Test
    void shouldFailFastWhenSecretIsMissing() {
        contextRunner
                .withPropertyValues("app.jwt.expiration-seconds=3600")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasMessageContaining("app.jwt")
                            .rootCause()
                            .hasMessageContaining("JWT_SECRET é obrigatório");
                });
    }

    @Test
    void shouldFailFastWhenSecretIsTooShortForHs256() {
        contextRunner
                .withPropertyValues(
                        "app.jwt.secret=short-secret",
                        "app.jwt.expiration-seconds=3600")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .rootCause()
                            .hasMessageContaining("pelo menos 32 bytes");
                });
    }

    @Test
    void shouldFailFastWhenExpirationIsNotPositive() {
        contextRunner
                .withPropertyValues(
                        "app.jwt.secret=test-only-secret-with-at-least-32-bytes",
                        "app.jwt.expiration-seconds=0")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .rootCause()
                            .hasMessageContaining("JWT_EXPIRATION deve ser um número positivo");
                });
    }

    @Test
    void shouldFailFastWhenExpirationExceedsMaximum() {
        contextRunner
                .withPropertyValues(
                        "app.jwt.secret=test-only-secret-with-at-least-32-bytes",
                        "app.jwt.expiration-seconds=3601")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .rootCause()
                            .hasMessageContaining("JWT_EXPIRATION deve ser no máximo 3600 segundos");
                });
    }

    @Test
    void shouldRedactSecretFromToString() {
        String originalSecret = "test-only-secret-that-must-never-appear";
        JwtProperties properties = new JwtProperties(originalSecret, 3600);

        assertThat(properties.toString())
                .contains("secret=[REDACTED]")
                .contains("expirationSeconds=3600")
                .doesNotContain(originalSecret);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(JwtProperties.class)
    static class TestConfiguration {
    }
}
