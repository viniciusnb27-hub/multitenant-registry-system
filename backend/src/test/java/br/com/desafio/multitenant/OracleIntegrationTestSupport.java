package br.com.desafio.multitenant;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.oracle.OracleContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;

abstract class OracleIntegrationTestSupport {

    private static final DockerImageName ORACLE_IMAGE =
            DockerImageName.parse("gvenzl/oracle-free:23.26.2-slim");

    private static final OracleContainer ORACLE = new OracleContainer(ORACLE_IMAGE)
            .withUsername("multitenant_it")
            .withPassword("MultitenantIt123")
            .withStartupTimeout(Duration.ofMinutes(3));

    static {
        ORACLE.start();
    }

    @DynamicPropertySource
    static void configureOracle(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", ORACLE::getJdbcUrl);
        registry.add("spring.datasource.username", ORACLE::getUsername);
        registry.add("spring.datasource.password", ORACLE::getPassword);
    }
}
