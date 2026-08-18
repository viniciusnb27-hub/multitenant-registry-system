package br.com.desafio.multitenant.auth.infrastructure;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.nio.charset.StandardCharsets;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        @NotBlank(message = "JWT_SECRET é obrigatório") String secret,
        @Positive(message = "JWT_EXPIRATION deve ser um número positivo")
        @Max(value = 3600, message = "JWT_EXPIRATION deve ser no máximo 3600 segundos")
        long expirationSeconds) {

    private static final int MINIMUM_HS256_SECRET_BYTES = 32;

    @AssertTrue(message = "JWT_SECRET deve possuir pelo menos 32 bytes para uso seguro com HS256")
    public boolean isSecretStrongEnoughForHs256() {
        return secret != null
                && secret.getBytes(StandardCharsets.UTF_8).length >= MINIMUM_HS256_SECRET_BYTES;
    }

    @Override
    public String toString() {
        return "JwtProperties[secret=[REDACTED], expirationSeconds="
                + expirationSeconds
                + "]";
    }
}
