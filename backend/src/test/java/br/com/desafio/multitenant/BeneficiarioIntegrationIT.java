package br.com.desafio.multitenant;

import br.com.desafio.multitenant.auth.application.AuthenticationService;
import br.com.desafio.multitenant.beneficiario.domain.Beneficiario;
import br.com.desafio.multitenant.beneficiario.domain.StatusBeneficiario;
import br.com.desafio.multitenant.beneficiario.domain.TipoBeneficiario;
import br.com.desafio.multitenant.beneficiario.infrastructure.BeneficiarioRepository;
import br.com.desafio.multitenant.pessoa.domain.Pessoa;
import br.com.desafio.multitenant.shared.web.CorrelationIdFilter;
import br.com.desafio.multitenant.tenant.infrastructure.TenantContextFilter;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Date;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("oracle-integration-database")
class BeneficiarioIntegrationIT extends OracleIntegrationTestSupport {

    private static final String CURITIBA = "unimed-curitiba";
    private static final String FLORIANOPOLIS = "unimed-florianopolis";
    private static final String FIXTURE_PREFIX = "IT-BEN-";
    private static final String CORRELATION_ID = "beneficiario-oracle-it";
    private static final LocalDate ADHESION_DATE = LocalDate.of(2025, 1, 10);

    private static final List<String> INTERNAL_ERROR_MARKERS = List.of(
            "ORA-",
            "SQL",
            "UK_BENEFICIARIO",
            "FK_BENEFICIARIO",
            "CONSTRAINT",
            "HIBERNATE",
            "JDBC",
            "STACKTRACE",
            "STACK_TRACE",
            "EXCEPTION"
    );

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthenticationService authenticationService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private BeneficiarioRepository beneficiarioRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @PersistenceContext
    private EntityManager entityManager;

    private String accessToken;

    @BeforeAll
    void authenticateOperator() {
        accessToken = authenticationService.authenticate("osvaldo", "Osvaldo@123")
                .accessToken();
    }

    @BeforeEach
    void cleanBeforeTest() {
        deleteOwnedFixtures();
    }

    @AfterEach
    void cleanAfterTest() {
        deleteOwnedFixtures();
    }

    @AfterAll
    void cleanAfterClass() {
        deleteOwnedFixtures();
    }

    @Test
    void scenarios01And02ListsContainOnlyTheSelectedTenantRows() throws Exception {
        MvcResult curitibaResult = mockMvc.perform(tenantRequest(
                        get("/api/v1/beneficiarios")
                                .param("page", "0")
                                .param("size", "100")
                                .param("sort", "matricula,asc"),
                        CURITIBA))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();

        MvcResult florianopolisResult = mockMvc.perform(tenantRequest(
                        get("/api/v1/beneficiarios")
                                .param("page", "0")
                                .param("size", "100")
                                .param("sort", "matricula,asc"),
                        FLORIANOPOLIS))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();

        Set<Long> expectedCuritiba = beneficiaryIdsInTenant(CURITIBA);
        Set<Long> expectedFlorianopolis = beneficiaryIdsInTenant(FLORIANOPOLIS);
        Set<Long> actualCuritiba = responseIds(curitibaResult);
        Set<Long> actualFlorianopolis = responseIds(florianopolisResult);

        assertEquals(expectedCuritiba, actualCuritiba);
        assertEquals(expectedFlorianopolis, actualFlorianopolis);
        assertEquals(expectedCuritiba.size(), jsonLong(curitibaResult, "$.totalElements"));
        assertEquals(
                expectedFlorianopolis.size(),
                jsonLong(florianopolisResult, "$.totalElements"));
        assertTrue(disjoint(actualCuritiba, actualFlorianopolis));
        assertTenantIsNotExposed(curitibaResult);
        assertTenantIsNotExposed(florianopolisResult);
    }

    @Test
    void scenarios03To07CrossTenantOperationsReturn404AndPreserveOriginal()
            throws Exception {
        String targetMatricula = FIXTURE_PREFIX + "CROSS-TENANT-TARGET";
        createBeneficiario(
                FLORIANOPOLIS,
                personIdByCpf("10000002224"),
                targetMatricula,
                "DEPENDENTE",
                "INATIVO");
        BeneficiarioSnapshot original = snapshotByTenantAndMatricula(
                FLORIANOPOLIS, targetMatricula);

        MvcResult getResult = mockMvc.perform(tenantRequest(
                        get("/api/v1/beneficiarios/{id}", original.id()),
                        CURITIBA))
                .andReturn();
        assertSafeProblem(getResult, 404, "BENEFICIARY_NOT_FOUND");

        MvcResult putResult = mockMvc.perform(tenantRequest(
                                put("/api/v1/beneficiarios/{id}", original.id())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(updateJson(
                                                personIdByCpf("10000002496"),
                                                FIXTURE_PREFIX + "CROSS-TENANT-CHANGE",
                                                "TITULAR",
                                                "ATIVO",
                                                ADHESION_DATE,
                                                original.version())),
                                CURITIBA))
                .andReturn();
        assertSafeProblem(putResult, 404, "BENEFICIARY_NOT_FOUND");

        MvcResult deleteResult = mockMvc.perform(tenantRequest(
                        delete("/api/v1/beneficiarios/{id}", original.id()),
                        CURITIBA))
                .andReturn();
        assertSafeProblem(deleteResult, 404, "BENEFICIARY_NOT_FOUND");

        assertEquals(original, snapshotByTenantAndMatricula(
                FLORIANOPOLIS, original.matricula()));
        mockMvc.perform(tenantRequest(
                        get("/api/v1/beneficiarios/{id}", original.id()),
                        FLORIANOPOLIS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(original.id()))
                .andExpect(jsonPath("$.pessoa.id").value(original.pessoaId()))
                .andExpect(jsonPath("$.matricula").value(original.matricula()))
                .andExpect(jsonPath("$.tipo").value(original.tipo()))
                .andExpect(jsonPath("$.status").value(original.status()))
                .andExpect(jsonPath("$.version").value(original.version()));
    }

    @Test
    void scenarios08And11SameMatriculaAndPessoaAreAllowedAcrossTenants()
            throws Exception {
        Long pessoaId = personIdByCpf("10000002496");
        String matricula = FIXTURE_PREFIX + "SHARED";

        CreatedBeneficiario curitiba = createBeneficiario(
                CURITIBA, pessoaId, "  it-ben-shared  ", "TITULAR", "ATIVO");
        CreatedBeneficiario florianopolis = createBeneficiario(
                FLORIANOPOLIS, pessoaId, matricula, "TITULAR", "ATIVO");

        assertNotEquals(curitiba.id(), florianopolis.id());
        assertEquals(2, count("""
                select count(*)
                from beneficiario
                where pessoa_id = ? and matricula = ?
                  and tenant_id in (?, ?)
                """, pessoaId, matricula, CURITIBA, FLORIANOPOLIS));
        assertEquals(2, count("""
                select count(distinct tenant_id)
                from beneficiario
                where pessoa_id = ? and matricula = ?
                """, pessoaId, matricula));
    }

    @Test
    void scenarios09And17DuplicateMatriculaReturnsSafeConflictWithoutDatabaseDetails()
            throws Exception {
        Long firstPersonId = personIdByCpf("10000002224");
        Long secondPersonId = personIdByCpf("10000002305");
        String matricula = FIXTURE_PREFIX + "DUPLICATE";
        createBeneficiario(
                CURITIBA, firstPersonId, matricula, "TITULAR", "ATIVO");

        MvcResult duplicateResult = mockMvc.perform(tenantRequest(
                                post("/api/v1/beneficiarios")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(createJson(
                                                secondPersonId,
                                                matricula,
                                                "DEPENDENTE",
                                                "ATIVO")),
                                CURITIBA))
                .andReturn();

        assertSafeProblem(duplicateResult, 409, "MATRICULA_ALREADY_EXISTS");
        assertEquals(1, count("""
                select count(*) from beneficiario
                where tenant_id = ? and matricula = ?
                """, CURITIBA, matricula));
    }

    @Test
    void scenario10OracleConstraintProtectsConcurrentSameTenantInsert()
            throws Exception {
        Long firstPersonId = personIdByCpf("10000002062");
        Long secondPersonId = personIdByCpf("10000002143");
        String matricula = FIXTURE_PREFIX + "RACE";
        CountDownLatch firstInsertFlushed = new CountDownLatch(1);
        CountDownLatch secondTransactionObservedGap = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<Long> winningInsert = executor.submit(() ->
                    inRequiresNewTransaction(() -> {
                        Long id = persistBeneficiario(firstPersonId, CURITIBA, matricula);
                        firstInsertFlushed.countDown();
                        await(secondTransactionObservedGap);
                        return id;
                    }));

            Future<Throwable> losingInsert = executor.submit(() -> {
                await(firstInsertFlushed);
                try {
                    runInRequiresNewTransaction(() -> {
                        int visibleRows;
                        try {
                            visibleRows = count("""
                                    select count(*) from beneficiario
                                    where tenant_id = ? and matricula = ?
                                    """, CURITIBA, matricula);
                        } finally {
                            secondTransactionObservedGap.countDown();
                        }
                        assertEquals(0, visibleRows);
                        persistBeneficiario(secondPersonId, CURITIBA, matricula);
                    });
                    return null;
                } catch (Throwable failure) {
                    return failure;
                }
            });

            Long winningId = winningInsert.get(30, TimeUnit.SECONDS);
            Throwable failure = losingInsert.get(30, TimeUnit.SECONDS);

            assertNotNull(winningId);
            assertNotNull(failure);
            assertTrue(hasSqlErrorCode(failure, 1),
                    "Oracle deveria resolver a corrida com ORA-00001");
            assertEquals(1, count("""
                    select count(*) from beneficiario
                    where tenant_id = ? and matricula = ?
                    """, CURITIBA, matricula));
        } finally {
            firstInsertFlushed.countDown();
            secondTransactionObservedGap.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));
        }
    }

    @Test
    void scenario12CreateRejectsMissingPessoaWithoutCreatingRow() throws Exception {
        Long missingPessoaId = Objects.requireNonNull(jdbcTemplate.queryForObject(
                "select coalesce(max(id), 0) + 100000 from pessoa",
                Long.class));
        String matricula = FIXTURE_PREFIX + "MISSING-PERSON";

        MvcResult result = mockMvc.perform(tenantRequest(
                                post("/api/v1/beneficiarios")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(createJson(
                                                missingPessoaId,
                                                matricula,
                                                "TITULAR",
                                                "ATIVO")),
                                CURITIBA))
                .andReturn();

        assertSafeProblem(result, 404, "PERSON_NOT_FOUND");
        assertEquals(0, count("select count(*) from beneficiario where matricula = ?",
                matricula));
    }

    @Test
    void scenario13FiltersByNameStatusAndMatriculaInsideSelectedTenant()
            throws Exception {
        MvcResult nameResult = filteredList(CURITIBA, "nome", "JOAO");
        List<String> names = responseStrings(nameResult, "$.content[*].pessoa.nome");
        assertFalse(names.isEmpty());
        assertTrue(names.stream().allMatch(name ->
                name.toLowerCase(Locale.ROOT).contains("joao")));
        assertIdsBelongToTenant(responseIds(nameResult), CURITIBA);

        MvcResult statusResult = filteredList(CURITIBA, "status", "INATIVO");
        List<String> statuses = responseStrings(statusResult, "$.content[*].status");
        assertFalse(statuses.isEmpty());
        assertTrue(statuses.stream().allMatch("INATIVO"::equals));
        assertIdsBelongToTenant(responseIds(statusResult), CURITIBA);

        MvcResult matriculaResult = filteredList(CURITIBA, "matricula", "cur-000");
        List<String> matriculas = responseStrings(
                matriculaResult, "$.content[*].matricula");
        assertFalse(matriculas.isEmpty());
        assertTrue(matriculas.stream().allMatch(matricula ->
                matricula.contains("CUR-000")));
        assertIdsBelongToTenant(responseIds(matriculaResult), CURITIBA);

        String literalMatricula = FIXTURE_PREFIX + "LITERAL%_";
        CreatedBeneficiario literal = createBeneficiario(
                CURITIBA,
                personIdByCpf("10000002496"),
                literalMatricula,
                "TITULAR",
                "ATIVO");
        MvcResult literalMatriculaResult = filteredList(
                CURITIBA, "matricula", "%_");
        assertEquals(List.of(literal.id()), responseIdList(literalMatriculaResult));

        MvcResult literalNameResult = filteredList(CURITIBA, "nome", "%_");
        assertEquals(0, jsonLong(literalNameResult, "$.totalElements"));
    }

    @Test
    void orderingByNameDataAdesaoAndDefaultWorksInOracleWithoutCrossingTenant()
            throws Exception {
        MvcResult defaultResult = orderedList(CURITIBA, null);
        assertEquals(
                orderedIdsFromDatabase("p.nome asc, b.id asc", CURITIBA),
                responseIdList(defaultResult));

        MvcResult nameDescendingResult = orderedList(CURITIBA, "nome,desc");
        assertEquals(
                orderedIdsFromDatabase("p.nome desc, b.id asc", CURITIBA),
                responseIdList(nameDescendingResult));

        MvcResult adhesionDateResult = orderedList(CURITIBA, "dataAdesao,asc");
        assertEquals(
                orderedIdsFromDatabase("b.data_adesao asc, b.id asc", CURITIBA),
                responseIdList(adhesionDateResult));
    }

    @Test
    void scenario14PaginationNeverMixesTenantsOrRepeatsRows() throws Exception {
        Set<Long> expected = beneficiaryIdsInTenantWithStatus(CURITIBA, "ATIVO");
        Set<Long> accumulated = new HashSet<>();
        int page = 0;
        int totalPages;

        do {
            MvcResult result = mockMvc.perform(tenantRequest(
                            get("/api/v1/beneficiarios")
                                    .param("page", Integer.toString(page))
                                    .param("size", "5")
                                    .param("status", "ATIVO")
                                    .param("sort", "nome,asc"),
                            CURITIBA))
                    .andExpect(status().isOk())
                    .andReturn();

            Set<Long> pageIds = responseIds(result);
            assertTrue(expected.containsAll(pageIds));
            assertTrue(accumulated.stream().noneMatch(pageIds::contains));
            accumulated.addAll(pageIds);
            assertEquals(expected.size(), jsonLong(result, "$.totalElements"));
            totalPages = Math.toIntExact(jsonLong(result, "$.totalPages"));
            page++;
        } while (page < totalPages);

        assertEquals(expected, accumulated);
    }

    @Test
    void scenarios15And16UpdateIncrementsVersionAndRejectsTheOldVersion()
            throws Exception {
        Long pessoaId = personIdByCpf("10000001929");
        String matricula = FIXTURE_PREFIX + "VERSION";
        CreatedBeneficiario created = createBeneficiario(
                CURITIBA, pessoaId, matricula, "TITULAR", "ATIVO");
        long initialVersion = created.version();

        MvcResult updateResult = mockMvc.perform(tenantRequest(
                                put("/api/v1/beneficiarios/{id}", created.id())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(updateJson(
                                                pessoaId,
                                                matricula,
                                                "DEPENDENTE",
                                                "INATIVO",
                                                ADHESION_DATE,
                                                initialVersion)),
                                CURITIBA))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.version").value(initialVersion + 1))
                .andExpect(jsonPath("$.status").value("INATIVO"))
                .andReturn();
        assertTenantIsNotExposed(updateResult);

        mockMvc.perform(tenantRequest(
                        get("/api/v1/beneficiarios/{id}", created.id()),
                        CURITIBA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(initialVersion + 1))
                .andExpect(jsonPath("$.tipo").value("DEPENDENTE"))
                .andExpect(jsonPath("$.status").value("INATIVO"));

        MvcResult staleResult = mockMvc.perform(tenantRequest(
                                put("/api/v1/beneficiarios/{id}", created.id())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(updateJson(
                                                pessoaId,
                                                matricula,
                                                "TITULAR",
                                                "ATIVO",
                                                ADHESION_DATE,
                                                initialVersion)),
                                CURITIBA))
                .andReturn();
        assertSafeProblem(staleResult, 409, "STALE_RESOURCE");

        mockMvc.perform(tenantRequest(
                        get("/api/v1/beneficiarios/{id}", created.id()),
                        CURITIBA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(initialVersion + 1))
                .andExpect(jsonPath("$.tipo").value("DEPENDENTE"))
                .andExpect(jsonPath("$.status").value("INATIVO"));
    }

    @Test
    void jpaOptimisticLockProtectsBeneficiarioAcrossIndependentTransactions() {
        Long pessoaId = personIdByCpf("10000001929");
        String matricula = FIXTURE_PREFIX + "JPA-VERSION";
        Long beneficiarioId = inRequiresNewTransaction(() ->
                persistBeneficiario(pessoaId, CURITIBA, matricula));

        Beneficiario stale = inRequiresNewTransaction(() -> beneficiarioRepository
                .findByIdAndTenantId(beneficiarioId, CURITIBA)
                .orElseThrow());
        Long initialVersion = stale.getVersion();
        var createdAt = stale.getCreatedAt();
        var initialUpdatedAt = stale.getUpdatedAt();
        assertNotNull(createdAt);
        assertNotNull(initialUpdatedAt);

        runInRequiresNewTransaction(() -> {
            Beneficiario winner = beneficiarioRepository
                    .findByIdAndTenantId(beneficiarioId, CURITIBA)
                    .orElseThrow();
            winner.update(
                    winner.getPessoa(),
                    matricula,
                    TipoBeneficiario.DEPENDENTE,
                    StatusBeneficiario.INATIVO,
                    ADHESION_DATE);
            beneficiarioRepository.saveAndFlush(winner);
        });

        stale.update(
                stale.getPessoa(),
                matricula,
                TipoBeneficiario.TITULAR,
                StatusBeneficiario.ATIVO,
                ADHESION_DATE.plusDays(1));

        assertThrows(
                ObjectOptimisticLockingFailureException.class,
                () -> inRequiresNewTransaction(() ->
                        beneficiarioRepository.saveAndFlush(stale)));

        Beneficiario persisted = inRequiresNewTransaction(() -> beneficiarioRepository
                .findByIdAndTenantId(beneficiarioId, CURITIBA)
                .orElseThrow());
        assertEquals(TipoBeneficiario.DEPENDENTE, persisted.getTipo());
        assertEquals(StatusBeneficiario.INATIVO, persisted.getStatus());
        assertEquals(ADHESION_DATE, persisted.getDataAdesao());
        assertEquals(initialVersion + 1, persisted.getVersion());
        assertEquals(createdAt, persisted.getCreatedAt());
        assertTrue(persisted.getUpdatedAt().isAfter(initialUpdatedAt));
    }

    private CreatedBeneficiario createBeneficiario(
            String tenantId,
            Long pessoaId,
            String matricula,
            String tipo,
            String statusValue
    ) throws Exception {
        String normalizedMatricula = matricula.trim().toUpperCase(Locale.ROOT);
        MvcResult result = mockMvc.perform(tenantRequest(
                                post("/api/v1/beneficiarios")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(createJson(
                                                pessoaId,
                                                matricula,
                                                tipo,
                                                statusValue)),
                                tenantId))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.pessoa.id").value(pessoaId))
                .andExpect(jsonPath("$.matricula").value(normalizedMatricula))
                .andExpect(jsonPath("$.tipo").value(tipo))
                .andExpect(jsonPath("$.status").value(statusValue))
                .andReturn();
        assertTenantIsNotExposed(result);

        Long id = jsonLong(result, "$.id");
        long version = jsonLong(result, "$.version");
        assertTrue(result.getResponse().getHeader(HttpHeaders.LOCATION).endsWith(
                "/api/v1/beneficiarios/" + id));
        return new CreatedBeneficiario(id, version);
    }

    private MvcResult filteredList(String tenantId, String parameter, String value)
            throws Exception {
        MvcResult result = mockMvc.perform(tenantRequest(
                        get("/api/v1/beneficiarios")
                                .param("page", "0")
                                .param("size", "100")
                                .param(parameter, value),
                        tenantId))
                .andExpect(status().isOk())
                .andReturn();
        assertTenantIsNotExposed(result);
        return result;
    }

    private MvcResult orderedList(String tenantId, String sort) throws Exception {
        MockHttpServletRequestBuilder request = get("/api/v1/beneficiarios")
                .param("page", "0")
                .param("size", "100");
        if (sort != null) {
            request.param("sort", sort);
        }
        MvcResult result = mockMvc.perform(tenantRequest(request, tenantId))
                .andExpect(status().isOk())
                .andReturn();
        assertTenantIsNotExposed(result);
        assertIdsBelongToTenant(responseIds(result), tenantId);
        return result;
    }

    private MockHttpServletRequestBuilder tenantRequest(
            MockHttpServletRequestBuilder request,
            String tenantId
    ) {
        return request
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .header(TenantContextFilter.TENANT_HEADER, tenantId)
                .header(CorrelationIdFilter.HEADER_NAME, CORRELATION_ID)
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON);
    }

    private static String createJson(
            Long pessoaId,
            String matricula,
            String tipo,
            String statusValue
    ) {
        return """
                {
                  "pessoaId":%d,
                  "matricula":"%s",
                  "tipo":"%s",
                  "status":"%s",
                  "dataAdesao":"%s"
                }
                """.formatted(
                pessoaId, matricula, tipo, statusValue, ADHESION_DATE);
    }

    private static String updateJson(
            Long pessoaId,
            String matricula,
            String tipo,
            String statusValue,
            LocalDate dataAdesao,
            long version
    ) {
        return """
                {
                  "pessoaId":%d,
                  "matricula":"%s",
                  "tipo":"%s",
                  "status":"%s",
                  "dataAdesao":"%s",
                  "version":%d
                }
                """.formatted(
                pessoaId, matricula, tipo, statusValue, dataAdesao, version);
    }

    private void assertSafeProblem(
            MvcResult result,
            int expectedStatus,
            String expectedCode
    ) throws Exception {
        assertEquals(expectedStatus, result.getResponse().getStatus());
        MediaType responseType = MediaType.parseMediaType(
                Objects.requireNonNull(result.getResponse().getContentType()));
        assertTrue(responseType.isCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        assertEquals(expectedCode, jsonString(result, "$.code"));
        assertEquals(CORRELATION_ID, result.getResponse().getHeader(
                CorrelationIdFilter.HEADER_NAME));
        assertEquals(CORRELATION_ID, jsonString(result, "$.correlationId"));

        String upperBody = result.getResponse().getContentAsString()
                .toUpperCase(Locale.ROOT);
        for (String marker : INTERNAL_ERROR_MARKERS) {
            assertFalse(upperBody.contains(marker),
                    () -> "ProblemDetail expôs detalhe interno: " + marker);
        }
    }

    private static void assertTenantIsNotExposed(MvcResult result) throws Exception {
        assertFalse(result.getResponse().getContentAsString().contains("\"tenantId\""));
    }

    private void assertIdsBelongToTenant(Set<Long> ids, String tenantId) {
        Set<Long> expected = beneficiaryIdsInTenant(tenantId);
        assertTrue(expected.containsAll(ids));
    }

    private Set<Long> beneficiaryIdsInTenant(String tenantId) {
        return new HashSet<>(jdbcTemplate.query(
                "select id from beneficiario where tenant_id = ?",
                (resultSet, rowNumber) -> resultSet.getLong(1),
                tenantId));
    }

    private Set<Long> beneficiaryIdsInTenantWithStatus(String tenantId, String statusValue) {
        return new HashSet<>(jdbcTemplate.query(
                "select id from beneficiario where tenant_id = ? and status = ?",
                (resultSet, rowNumber) -> resultSet.getLong(1),
                tenantId,
                statusValue));
    }

    private List<Long> orderedIdsFromDatabase(String orderBy, String tenantId) {
        String sql = """
                select b.id
                from beneficiario b
                join pessoa p on p.id = b.pessoa_id
                where b.tenant_id = ?
                order by %s
                """.formatted(orderBy);
        return jdbcTemplate.query(
                sql,
                (resultSet, rowNumber) -> resultSet.getLong(1),
                tenantId);
    }

    private BeneficiarioSnapshot snapshotByTenantAndMatricula(
            String tenantId,
            String matricula
    ) {
        return jdbcTemplate.queryForObject("""
                        select id, pessoa_id, matricula, tipo, status,
                               data_adesao, version
                        from beneficiario
                        where tenant_id = ? and matricula = ?
                        """,
                (resultSet, rowNumber) -> {
                    Date date = resultSet.getDate("data_adesao");
                    return new BeneficiarioSnapshot(
                            resultSet.getLong("id"),
                            resultSet.getLong("pessoa_id"),
                            resultSet.getString("matricula"),
                            resultSet.getString("tipo"),
                            resultSet.getString("status"),
                            date == null ? null : date.toLocalDate(),
                            resultSet.getLong("version"));
                },
                tenantId,
                matricula);
    }

    private Long personIdByCpf(String cpf) {
        return Objects.requireNonNull(jdbcTemplate.queryForObject(
                "select id from pessoa where cpf = ?",
                Long.class,
                cpf));
    }

    private Long persistBeneficiario(Long pessoaId, String tenantId, String matricula) {
        Pessoa pessoa = entityManager.getReference(Pessoa.class, pessoaId);
        Beneficiario beneficiario = new Beneficiario(
                pessoa,
                tenantId,
                matricula,
                TipoBeneficiario.TITULAR,
                StatusBeneficiario.ATIVO,
                ADHESION_DATE);
        entityManager.persist(beneficiario);
        entityManager.flush();
        return beneficiario.getId();
    }

    private void deleteOwnedFixtures() {
        runInRequiresNewTransaction(() -> jdbcTemplate.update(
                "delete from beneficiario where matricula like ?",
                FIXTURE_PREFIX + "%"));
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

    private static Set<Long> responseIds(MvcResult result) throws Exception {
        List<Long> values = responseIdList(result);
        Set<Long> ids = new HashSet<>();
        ids.addAll(values);
        assertEquals(values.size(), ids.size(), "A resposta repetiu IDs");
        return ids;
    }

    private static List<Long> responseIdList(MvcResult result) throws Exception {
        List<?> values = JsonPath.read(
                result.getResponse().getContentAsString(), "$.content[*].id");
        return values.stream()
                .map(value -> ((Number) value).longValue())
                .toList();
    }

    private static List<String> responseStrings(MvcResult result, String path)
            throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), path);
    }

    private static long jsonLong(MvcResult result, String path) throws Exception {
        Number value = JsonPath.read(result.getResponse().getContentAsString(), path);
        return value.longValue();
    }

    private static String jsonString(MvcResult result, String path) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), path);
    }

    private static boolean disjoint(Set<Long> first, Set<Long> second) {
        return first.stream().noneMatch(second::contains);
    }

    private static boolean hasSqlErrorCode(Throwable failure, int expectedErrorCode) {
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

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(20, TimeUnit.SECONDS)) {
                fail("Timeout aguardando coordenação das transações Oracle");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Thread interrompida durante teste Oracle", exception);
        }
    }

    private record CreatedBeneficiario(Long id, long version) {
    }

    private record BeneficiarioSnapshot(
            Long id,
            Long pessoaId,
            String matricula,
            String tipo,
            String status,
            LocalDate dataAdesao,
            long version
    ) {
    }
}
