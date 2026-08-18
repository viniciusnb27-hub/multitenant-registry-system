package br.com.desafio.multitenant;

import br.com.desafio.multitenant.auth.application.AuthenticationResult;
import br.com.desafio.multitenant.auth.application.AuthenticationService;
import br.com.desafio.multitenant.auth.domain.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.oracle.OracleContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("test")
class SchemaMigrationIT {

    private static final DockerImageName ORACLE_IMAGE =
            DockerImageName.parse("gvenzl/oracle-free:23.26.2-slim");

    @Container
    static final OracleContainer ORACLE = new OracleContainer(ORACLE_IMAGE)
            .withUsername("multitenant_it")
            .withPassword("MultitenantIt123")
            .withStartupTimeout(Duration.ofMinutes(3));

    @DynamicPropertySource
    static void configureOracle(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", ORACLE::getJdbcUrl);
        registry.add("spring.datasource.username", ORACLE::getUsername);
        registry.add("spring.datasource.password", ORACLE::getPassword);
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AuthenticationService authenticationService;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Test
    void flywayCreatesValidatedSchemaAndLoadsDemoData() {
        assertEquals(2, count("""
                select count(*)
                from "flyway_schema_history"
                where "success" = 1
                """));
        assertEquals(3, count("select count(*) from tenant"));
        assertEquals(4, count("select count(*) from app_user"));
        assertEquals(24, count("select count(*) from pessoa"));
        assertEquals(42, count("select count(*) from beneficiario"));
        assertEquals(2, count("""
                select count(distinct tenant_id)
                from beneficiario
                where pessoa_id = 1
                """));
        assertEquals(3, count("""
                select count(distinct tenant_id)
                from beneficiario
                where matricula = 'ABC-123'
                """));
    }

    @Test
    void authenticatesSeedUsersThroughOracleRepositoryAndIssuesExpectedClaims() {
        AuthenticationResult admin = authenticationService.authenticate("  ADMIN  ", "Admin@123");
        AuthenticationResult osvaldo = authenticationService.authenticate("osvaldo", "Osvaldo@123");
        AuthenticationResult fabricio = authenticationService.authenticate("fabricio", "Fabricio@123");
        AuthenticationResult daniela = authenticationService.authenticate("daniela", "Daniela@123");

        assertEquals(
                List.of(UserRole.GLOBAL_ADMIN, UserRole.TENANT_OPERATOR),
                admin.user().roles());
        assertEquals(
                List.of("unimed-curitiba", "unimed-florianopolis", "unimed-joinville"),
                tenantIds(admin));
        assertEquals(
                List.of("unimed-curitiba", "unimed-florianopolis"),
                tenantIds(osvaldo));
        assertEquals(List.of("unimed-curitiba"), tenantIds(fabricio));
        assertEquals(List.of(UserRole.GLOBAL_ADMIN), daniela.user().roles());
        assertEquals(List.of(), tenantIds(daniela));

        Jwt token = jwtDecoder.decode(admin.accessToken());
        assertEquals("admin", token.getSubject());
        assertEquals(List.of("GLOBAL_ADMIN", "TENANT_OPERATOR"), token.getClaimAsStringList("roles"));
        assertEquals(
                List.of("unimed-curitiba", "unimed-florianopolis", "unimed-joinville"),
                token.getClaimAsStringList("tenantIds"));
    }

    private static List<String> tenantIds(AuthenticationResult result) {
        return result.user().tenants().stream().map(tenant -> tenant.id()).toList();
    }

    private int count(String sql) {
        Integer result = jdbcTemplate.queryForObject(sql, Integer.class);
        return result == null ? 0 : result;
    }
}
