package br.com.desafio.multitenant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.oracle.OracleContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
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

    private int count(String sql) {
        Integer result = jdbcTemplate.queryForObject(sql, Integer.class);
        return result == null ? 0 : result;
    }
}
