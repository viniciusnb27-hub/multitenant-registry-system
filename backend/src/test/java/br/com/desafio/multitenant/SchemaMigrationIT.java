package br.com.desafio.multitenant;

import br.com.desafio.multitenant.auth.application.AuthenticationResult;
import br.com.desafio.multitenant.auth.application.AuthenticationService;
import br.com.desafio.multitenant.auth.domain.UserRole;
import br.com.desafio.multitenant.beneficiario.domain.Beneficiario;
import br.com.desafio.multitenant.beneficiario.domain.StatusBeneficiario;
import br.com.desafio.multitenant.beneficiario.domain.TipoBeneficiario;
import br.com.desafio.multitenant.pessoa.domain.Pessoa;
import br.com.desafio.multitenant.pessoa.infrastructure.PessoaRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.oracle.OracleContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SchemaMigrationIT {

    private static final String UNIQUE_CPF_FIXTURE = "52998224725";
    private static final String REFERENCED_CPF_FIXTURE = "16899535009";
    private static final String REFERENCED_MATRICULA_FIXTURE = "IT-FK-DELETE-001";
    private static final String OPTIMISTIC_LOCK_CPF_FIXTURE = "11144477735";
    private static final String HTTP_OPTIMISTIC_LOCK_CPF_FIXTURE = "01234567890";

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

    @Autowired
    private Flyway flyway;

    @Autowired
    private PessoaRepository pessoaRepository;

    @Autowired
    private MockMvc mockMvc;

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void flywayCreatesValidatedSchemaAndLoadsDemoData() {
        flyway.validate();
        MigrationInfoService migrationInfo = flyway.info();

        assertNotNull(migrationInfo.current());
        assertEquals("2", migrationInfo.current().getVersion().getVersion());
        assertEquals(
                List.of("1", "2"),
                Arrays.stream(migrationInfo.applied())
                        .map(migration -> migration.getVersion().getVersion())
                        .toList());
        assertEquals(0, migrationInfo.pending().length);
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

    @Test
    void pessoaFiltersPaginationAndAllowedCreatedAtSortRunOnOracle() {
        Page<Pessoa> result = inRequiresNewTransaction(() ->
                pessoaRepository.findAllWithFilters(
                        "VINICIUS",
                        "100000020",
                        PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt"))));

        assertEquals(1, result.getTotalElements());
        assertEquals(1, result.getContent().size());
        assertEquals("Vinicius Novak", result.getContent().get(0).getNome());
        assertEquals("10000002062", result.getContent().get(0).getCpf());

        assertEquals(0, inRequiresNewTransaction(() -> pessoaRepository.findAllWithFilters(
                "%",
                null,
                PageRequest.of(0, 10, Sort.by("nome")))).getTotalElements());
        assertEquals(0, inRequiresNewTransaction(() -> pessoaRepository.findAllWithFilters(
                "_",
                null,
                PageRequest.of(0, 10, Sort.by("nome")))).getTotalElements());
    }

    @Test
    void oracleUniqueConstraintRejectsDuplicateCpfAndRollsBackFailedInsert() {
        deletePessoaFixturesByCpf(UNIQUE_CPF_FIXTURE);
        try {
            inRequiresNewTransaction(() -> pessoaRepository.saveAndFlush(new Pessoa(
                    "Pessoa CPF original",
                    UNIQUE_CPF_FIXTURE,
                    LocalDate.of(1990, 1, 1),
                    "cpf.original@example.com")));

            DataIntegrityViolationException failure = assertThrows(
                    DataIntegrityViolationException.class,
                    () -> inRequiresNewTransaction(() -> pessoaRepository.saveAndFlush(new Pessoa(
                            "Pessoa CPF duplicado",
                            UNIQUE_CPF_FIXTURE,
                            LocalDate.of(1991, 2, 2),
                            "cpf.duplicado@example.com"))));

            assertTrue(hasSqlErrorCode(failure, 1), "Oracle deveria reportar ORA-00001");
            assertEquals(
                    1,
                    inRequiresNewTransaction(() -> count(
                            "select count(*) from pessoa where cpf = ?",
                            UNIQUE_CPF_FIXTURE)));
        } finally {
            deletePessoaFixturesByCpf(UNIQUE_CPF_FIXTURE);
        }
    }

    @Test
    void oracleForeignKeyBlocksDeletingReferencedPessoaAndRollsBackRemoval() {
        deleteReferencedPessoaFixture();
        ReferencedPessoaFixture fixture = inRequiresNewTransaction(() -> {
            Pessoa pessoa = pessoaRepository.saveAndFlush(new Pessoa(
                    "Pessoa referenciada",
                    REFERENCED_CPF_FIXTURE,
                    LocalDate.of(1985, 3, 3),
                    "pessoa.referenciada@example.com"));
            Beneficiario beneficiario = new Beneficiario(
                    pessoa,
                    "unimed-curitiba",
                    REFERENCED_MATRICULA_FIXTURE,
                    TipoBeneficiario.TITULAR,
                    StatusBeneficiario.ATIVO,
                    LocalDate.of(2025, 1, 10));
            entityManager.persist(beneficiario);
            entityManager.flush();
            return new ReferencedPessoaFixture(pessoa.getId(), beneficiario.getId());
        });

        try {
            DataIntegrityViolationException failure = assertThrows(
                    DataIntegrityViolationException.class,
                    () -> runInRequiresNewTransaction(() -> {
                        Pessoa referencedPessoa = pessoaRepository.findById(fixture.pessoaId())
                                .orElseThrow();
                        pessoaRepository.delete(referencedPessoa);
                        pessoaRepository.flush();
                    }));

            assertTrue(hasSqlErrorCode(failure, 2292), "Oracle deveria reportar ORA-02292");
            assertEquals(
                    1,
                    inRequiresNewTransaction(() -> count(
                            "select count(*) from pessoa where id = ?",
                            fixture.pessoaId())));
            assertEquals(
                    1,
                    inRequiresNewTransaction(() -> count(
                            "select count(*) from beneficiario where id = ? and pessoa_id = ?",
                            fixture.beneficiarioId(),
                            fixture.pessoaId())));
        } finally {
            deleteReferencedPessoaFixture();
        }
    }

    @Test
    void jpaOptimisticLockRejectsDetachedStalePessoaAcrossIndependentTransactions() {
        deletePessoaFixturesByCpf(OPTIMISTIC_LOCK_CPF_FIXTURE);
        Long pessoaId = inRequiresNewTransaction(() -> pessoaRepository.saveAndFlush(new Pessoa(
                "Pessoa concorrente",
                OPTIMISTIC_LOCK_CPF_FIXTURE,
                LocalDate.of(1988, 4, 4),
                "concorrencia.inicial@example.com")).getId());

        try {
            Pessoa stalePessoa = inRequiresNewTransaction(() -> pessoaRepository.findById(pessoaId)
                    .orElseThrow());
            Long initialVersion = stalePessoa.getVersion();

            runInRequiresNewTransaction(() -> {
                Pessoa winningPessoa = pessoaRepository.findById(pessoaId).orElseThrow();
                winningPessoa.update(
                        "Atualizacao vencedora",
                        OPTIMISTIC_LOCK_CPF_FIXTURE,
                        LocalDate.of(1988, 4, 4),
                        "concorrencia.vencedora@example.com");
                pessoaRepository.flush();
            });

            stalePessoa.update(
                    "Atualizacao obsoleta",
                    OPTIMISTIC_LOCK_CPF_FIXTURE,
                    LocalDate.of(1988, 4, 4),
                    "concorrencia.obsoleta@example.com");

            assertThrows(
                    ObjectOptimisticLockingFailureException.class,
                    () -> inRequiresNewTransaction(() -> pessoaRepository.saveAndFlush(stalePessoa)));

            Pessoa persistedPessoa = inRequiresNewTransaction(() -> pessoaRepository.findById(pessoaId)
                    .orElseThrow());
            assertEquals("Atualizacao vencedora", persistedPessoa.getNome());
            assertEquals("concorrencia.vencedora@example.com", persistedPessoa.getEmail());
            assertEquals(initialVersion + 1, persistedPessoa.getVersion());
        } finally {
            deletePessoaFixturesByCpf(OPTIMISTIC_LOCK_CPF_FIXTURE);
        }
    }

    @Test
    void pessoaHttpUpdateReturnsIncrementedVersionAndRejectsStaleVersionOnOracle()
            throws Exception {
        deletePessoaFixturesByCpf(HTTP_OPTIMISTIC_LOCK_CPF_FIXTURE);
        Pessoa fixture = inRequiresNewTransaction(() -> pessoaRepository.saveAndFlush(new Pessoa(
                "Pessoa versão HTTP",
                HTTP_OPTIMISTIC_LOCK_CPF_FIXTURE,
                LocalDate.of(1987, 5, 5),
                "versao.http.inicial@example.com")));
        Long pessoaId = fixture.getId();
        Long initialVersion = fixture.getVersion();
        String accessToken = authenticationService.authenticate("admin", "Admin@123")
                .accessToken();

        try {
            mockMvc.perform(get("/api/v1/pessoas/{id}", pessoaId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.version").value(initialVersion));

            mockMvc.perform(put("/api/v1/pessoas/{id}", pessoaId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updatePessoaJson(initialVersion, "Atualização vencedora")))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.nome").value("Atualização vencedora"))
                    .andExpect(jsonPath("$.cpf").value(HTTP_OPTIMISTIC_LOCK_CPF_FIXTURE))
                    .andExpect(jsonPath("$.version").value(initialVersion + 1));

            mockMvc.perform(get("/api/v1/pessoas/{id}", pessoaId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.nome").value("Atualização vencedora"))
                    .andExpect(jsonPath("$.version").value(initialVersion + 1));

            mockMvc.perform(put("/api/v1/pessoas/{id}", pessoaId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updatePessoaJson(initialVersion, "Atualização obsoleta")))
                    .andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith(
                            MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.code").value("STALE_RESOURCE"));
        } finally {
            deletePessoaFixturesByCpf(HTTP_OPTIMISTIC_LOCK_CPF_FIXTURE);
        }
    }

    private static List<String> tenantIds(AuthenticationResult result) {
        return result.user().tenants().stream().map(tenant -> tenant.id()).toList();
    }

    private static String updatePessoaJson(Long version, String nome) {
        return """
                {
                  "nome":"%s",
                  "cpf":"012.345.678-90",
                  "dataNascimento":"1987-05-05",
                  "email":"versao.http.atualizada@example.com",
                  "version":%d
                }
                """.formatted(nome, version);
    }

    private int count(String sql, Object... arguments) {
        Integer result = jdbcTemplate.queryForObject(sql, Integer.class, arguments);
        return result == null ? 0 : result;
    }

    private <T> T inRequiresNewTransaction(Supplier<T> operation) {
        T result = requiresNewTransaction().execute(status -> operation.get());
        return Objects.requireNonNull(result);
    }

    private void runInRequiresNewTransaction(Runnable operation) {
        requiresNewTransaction().executeWithoutResult(status -> operation.run());
    }

    private TransactionTemplate requiresNewTransaction() {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return transaction;
    }

    private void deletePessoaFixturesByCpf(String cpf) {
        runInRequiresNewTransaction(() -> jdbcTemplate.update(
                "delete from pessoa where cpf = ?",
                cpf));
    }

    private void deleteReferencedPessoaFixture() {
        runInRequiresNewTransaction(() -> {
            jdbcTemplate.update(
                    "delete from beneficiario where tenant_id = ? and matricula = ?",
                    "unimed-curitiba",
                    REFERENCED_MATRICULA_FIXTURE);
            jdbcTemplate.update(
                    "delete from pessoa where cpf = ?",
                    REFERENCED_CPF_FIXTURE);
        });
    }

    private boolean hasSqlErrorCode(Throwable failure, int expectedErrorCode) {
        Throwable current = failure;
        while (current != null) {
            if (current instanceof SQLException sqlException
                    && sqlException.getErrorCode() == expectedErrorCode) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private record ReferencedPessoaFixture(Long pessoaId, Long beneficiarioId) {
    }
}
