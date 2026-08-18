package br.com.desafio.multitenant.auth.infrastructure;

import br.com.desafio.multitenant.auth.application.AuthenticatedUser;
import br.com.desafio.multitenant.auth.domain.UserRole;
import br.com.desafio.multitenant.tenant.application.TenantSummary;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenServiceTest {

    private static final String TEST_SECRET =
            "test-only-hs256-secret-with-at-least-32-bytes";

    @Test
    void emitsHs256TokenWithOnlyRequiredClaims() {
        JwtProperties properties = new JwtProperties(TEST_SECRET, 3600L);
        SecretKey key = new SecretKeySpec(
                TEST_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        JwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        JwtTokenService tokenService = new JwtTokenService(encoder, properties);
        AuthenticatedUser user = new AuthenticatedUser(
                1L,
                "Administrador",
                "admin",
                List.of(UserRole.GLOBAL_ADMIN, UserRole.TENANT_OPERATOR),
                List.of(
                        new TenantSummary("unimed-curitiba", "Unimed Curitiba"),
                        new TenantSummary("unimed-joinville", "Unimed Joinville")));

        String token = tokenService.issue(user);
        Jwt decoded = decoder.decode(token);

        assertThat(decoded.getSubject()).isEqualTo("admin");
        assertThat(((Number) decoded.getClaim("userId")).longValue()).isEqualTo(1L);
        assertThat(decoded.getClaimAsString("username")).isEqualTo("admin");
        assertThat(decoded.getClaimAsStringList("roles"))
                .containsExactly("GLOBAL_ADMIN", "TENANT_OPERATOR");
        assertThat(decoded.getClaimAsStringList("tenantIds"))
                .containsExactly("unimed-curitiba", "unimed-joinville");
        assertThat(decoded.getIssuedAt()).isNotNull();
        assertThat(decoded.getExpiresAt()).isNotNull();
        assertThat(Duration.between(decoded.getIssuedAt(), decoded.getExpiresAt()))
                .isEqualTo(Duration.ofSeconds(3600L));
        assertThat(decoded.getClaims().keySet())
                .isEqualTo(Set.of(
                        "sub", "userId", "username", "roles", "tenantIds", "iat", "exp"));
        assertThat(decoded.getHeaders().get("alg")).isEqualTo("HS256");
        assertThat(decoded.getHeaders().get("typ")).isEqualTo("JWT");
        assertThat(decoded.getClaims()).doesNotContainKeys("password", "passwordHash");
        assertThat(tokenService.expirationSeconds()).isEqualTo(3600L);
    }
}
