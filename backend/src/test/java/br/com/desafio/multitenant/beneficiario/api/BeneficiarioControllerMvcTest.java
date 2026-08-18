package br.com.desafio.multitenant.beneficiario.api;

import br.com.desafio.multitenant.auth.infrastructure.JwtConfiguration;
import br.com.desafio.multitenant.auth.infrastructure.ProblemAccessDeniedHandler;
import br.com.desafio.multitenant.auth.infrastructure.ProblemAuthenticationEntryPoint;
import br.com.desafio.multitenant.beneficiario.application.BeneficiarioCreateCommand;
import br.com.desafio.multitenant.beneficiario.application.BeneficiarioService;
import br.com.desafio.multitenant.beneficiario.domain.Beneficiario;
import br.com.desafio.multitenant.beneficiario.domain.StatusBeneficiario;
import br.com.desafio.multitenant.beneficiario.domain.TipoBeneficiario;
import br.com.desafio.multitenant.beneficiario.infrastructure.BeneficiarioRepository;
import br.com.desafio.multitenant.pessoa.domain.Pessoa;
import br.com.desafio.multitenant.pessoa.infrastructure.PessoaMethodSecurityConfiguration;
import br.com.desafio.multitenant.pessoa.infrastructure.PessoaRepository;
import br.com.desafio.multitenant.shared.config.SecurityConfiguration;
import br.com.desafio.multitenant.shared.error.GlobalExceptionHandler;
import br.com.desafio.multitenant.shared.error.ProblemDetailsFactory;
import br.com.desafio.multitenant.shared.error.ProblemResponseWriter;
import br.com.desafio.multitenant.shared.web.CorrelationIdFilter;
import br.com.desafio.multitenant.tenant.domain.Tenant;
import br.com.desafio.multitenant.tenant.infrastructure.TenantContext;
import br.com.desafio.multitenant.tenant.infrastructure.TenantContextFilter;
import br.com.desafio.multitenant.tenant.infrastructure.TenantContextFilterRegistration;
import br.com.desafio.multitenant.tenant.infrastructure.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = BeneficiarioController.class)
@Import({
        SecurityConfiguration.class,
        JwtConfiguration.class,
        CorrelationIdFilter.class,
        ProblemDetailsFactory.class,
        ProblemResponseWriter.class,
        GlobalExceptionHandler.class,
        ProblemAuthenticationEntryPoint.class,
        ProblemAccessDeniedHandler.class,
        TenantContextFilter.class,
        TenantContextFilterRegistration.class,
        PessoaMethodSecurityConfiguration.class,
        BeneficiarioService.class
})
@ActiveProfiles("test")
class BeneficiarioControllerMvcTest {

    private static final String TENANT_A = "unimed-curitiba";
    private static final String TENANT_B = "unimed-florianopolis";
    private static final OffsetDateTime CREATED_AT =
            OffsetDateTime.of(2026, 8, 18, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final OffsetDateTime UPDATED_AT = CREATED_AT.plusMinutes(5);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BeneficiarioService beneficiarioService;

    @MockitoBean
    private BeneficiarioRepository beneficiarioRepository;

    @MockitoBean
    private PessoaRepository pessoaRepository;

    @MockitoBean
    private TenantRepository tenantRepository;

    @BeforeEach
    void prepareActiveTenantsAndPersistenceMetadata() {
        when(tenantRepository.findByIdAndAtivoTrue(TENANT_A))
                .thenReturn(Optional.of(mock(Tenant.class)));
        when(tenantRepository.findByIdAndAtivoTrue(TENANT_B))
                .thenReturn(Optional.of(mock(Tenant.class)));

        when(beneficiarioRepository.saveAndFlush(any(Beneficiario.class)))
                .thenAnswer(invocation -> {
                    Beneficiario beneficiario = invocation.getArgument(0);
                    if (beneficiario.getId() == null) {
                        ReflectionTestUtils.setField(beneficiario, "id", 43L);
                        ReflectionTestUtils.setField(beneficiario, "version", 0L);
                        ReflectionTestUtils.setField(beneficiario, "createdAt", CREATED_AT);
                    } else {
                        ReflectionTestUtils.setField(
                                beneficiario,
                                "version",
                                beneficiario.getVersion() + 1
                        );
                    }
                    ReflectionTestUtils.setField(beneficiario, "updatedAt", UPDATED_AT);
                    return beneficiario;
                });
    }

    @Test
    void requiresAuthenticationBeforeTenantHeader() throws Exception {
        mockMvc.perform(get("/api/v1/beneficiarios"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));

        mockMvc.perform(post("/api/v1/beneficiarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateJson(1L, "ABC-123")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void enforcesRequiredValidAuthorizedTenantAndOperatorRole() throws Exception {
        mockMvc.perform(get("/api/v1/beneficiarios").with(operator(TENANT_A)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TENANT_REQUIRED"));

        mockMvc.perform(get("/api/v1/beneficiarios")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, "Invalid_Tenant"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TENANT"));

        mockMvc.perform(get("/api/v1/beneficiarios")
                        .with(operator(TENANT_B))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("TENANT_ACCESS_DENIED"));

        mockMvc.perform(get("/api/v1/beneficiarios")
                        .with(globalAdminOnly(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        for (String unavailableTenant : List.of("unimed-inativo", "unimed-inexistente")) {
            when(tenantRepository.findByIdAndAtivoTrue(unavailableTenant))
                    .thenReturn(Optional.empty());
            mockMvc.perform(get("/api/v1/beneficiarios")
                            .with(operator(unavailableTenant))
                            .header(TenantContextFilter.TENANT_HEADER, unavailableTenant))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(
                            MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.code").value("TENANT_ACCESS_DENIED"));
        }
    }

    @Test
    void operatorCanCreateReadUpdateAndDeleteInsideSelectedTenant() throws Exception {
        Pessoa pessoa = pessoa(1L, "João da Silva", "10000000108");
        Pessoa novaPessoa = pessoa(2L, "Maria Oliveira", "10000000280");
        Beneficiario existing = beneficiario(
                10L, pessoa, TENANT_A, "ABC-123", StatusBeneficiario.ATIVO, 0L);
        when(pessoaRepository.findById(1L)).thenReturn(Optional.of(pessoa));
        when(pessoaRepository.findById(2L)).thenReturn(Optional.of(novaPessoa));
        when(beneficiarioRepository.findByIdAndTenantId(10L, TENANT_A))
                .thenReturn(Optional.of(existing));

        mockMvc.perform(post("/api/v1/beneficiarios")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateJson(1L, "  abc-123  ")))
                .andExpect(status().isCreated())
                .andExpect(header().string(
                        "Location", "http://localhost/api/v1/beneficiarios/43"))
                .andExpect(jsonPath("$.id").value(43))
                .andExpect(jsonPath("$.pessoa.id").value(1))
                .andExpect(jsonPath("$.pessoa.nome").value("João da Silva"))
                .andExpect(jsonPath("$.matricula").value("ABC-123"))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.tenantId").doesNotExist());

        mockMvc.perform(get("/api/v1/beneficiarios/10")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.pessoa.cpf").value("10000000108"))
                .andExpect(jsonPath("$.tenantId").doesNotExist());

        mockMvc.perform(put("/api/v1/beneficiarios/10")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUpdateJson(2L, " new-456 ", 0L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.pessoa.id").value(2))
                .andExpect(jsonPath("$.matricula").value("NEW-456"))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.tenantId").doesNotExist());

        mockMvc.perform(delete("/api/v1/beneficiarios/10")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(beneficiarioRepository).delete(existing);
        verify(beneficiarioRepository).flush();
    }

    @Test
    void appliesEnrollmentLengthLimitAfterTrimmingInCreateAndUpdate() throws Exception {
        Pessoa pessoa = pessoa(1L, "João da Silva", "10000000108");
        String rawMatricula = "  " + "a".repeat(64) + "  ";
        String normalizedMatricula = "A".repeat(64);
        Beneficiario existing = beneficiario(
                10L, pessoa, TENANT_A, "OLD-123", StatusBeneficiario.ATIVO, 0L);
        when(pessoaRepository.findById(1L)).thenReturn(Optional.of(pessoa));
        when(beneficiarioRepository.findByIdAndTenantId(10L, TENANT_A))
                .thenReturn(Optional.of(existing));

        mockMvc.perform(post("/api/v1/beneficiarios")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateJson(1L, rawMatricula)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.matricula").value(normalizedMatricula));

        mockMvc.perform(put("/api/v1/beneficiarios/10")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUpdateJson(1L, rawMatricula, 0L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matricula").value(normalizedMatricula));
    }

    @Test
    void listsOnlySelectedTenantWithFiltersPaginationAndSafeSort() throws Exception {
        Pessoa joao = pessoa(1L, "João da Silva", "10000000108");
        Pessoa maria = pessoa(2L, "Maria Oliveira", "10000000280");
        Beneficiario primeiro = beneficiario(
                10L, joao, TENANT_A, "ABC-123", StatusBeneficiario.ATIVO, 0L);
        Beneficiario segundo = beneficiario(
                11L, maria, TENANT_A, "ABC-456", StatusBeneficiario.ATIVO, 0L);
        when(beneficiarioRepository.findAllByTenantWithFilters(
                any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(
                        List.of(primeiro, segundo), PageRequest.of(1, 5), 7));

        mockMvc.perform(get("/api/v1/beneficiarios")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .param("page", "1")
                        .param("size", "5")
                        .param("nome", "  joão  ")
                        .param("status", "ATIVO")
                        .param("matricula", " abc ")
                        .param("sort", "status,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].tenantId").doesNotExist())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").value(7))
                .andExpect(jsonPath("$.totalPages").value(2));

        var pageableCaptor = org.mockito.ArgumentCaptor.forClass(Pageable.class);
        verify(beneficiarioRepository).findAllByTenantWithFilters(
                eq(TENANT_A),
                eq("joão"),
                eq(StatusBeneficiario.ATIVO),
                eq("ABC"),
                pageableCaptor.capture());
        Pageable pageable = pageableCaptor.getValue();
        assertThat(pageable.getPageNumber()).isEqualTo(1);
        assertThat(pageable.getPageSize()).isEqualTo(5);
        assertThat(pageable.getSort().getOrderFor("status").isDescending()).isTrue();
        assertThat(pageable.getSort().getOrderFor("id").isAscending()).isTrue();
        assertThatThrownBy(TenantContext::getRequiredTenantId)
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void usesDocumentedPaginationDefaultsAndDeterministicNameSort() throws Exception {
        when(beneficiarioRepository.findAllByTenantWithFilters(
                any(), any(), any(), any(), any(Pageable.class)))
                .thenAnswer(invocation -> new PageImpl<>(
                        List.of(), invocation.getArgument(4), 0));

        mockMvc.perform(get("/api/v1/beneficiarios")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20));

        var pageableCaptor = org.mockito.ArgumentCaptor.forClass(Pageable.class);
        verify(beneficiarioRepository).findAllByTenantWithFilters(
                eq(TENANT_A),
                isNull(),
                isNull(),
                isNull(),
                pageableCaptor.capture());
        Pageable pageable = pageableCaptor.getValue();
        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(20);
        assertThat(pageable.getSort().getOrderFor("pessoa.nome").isAscending()).isTrue();
        assertThat(pageable.getSort().getOrderFor("id").isAscending()).isTrue();
    }

    @Test
    void rejectsInvalidDtosUnknownTenantFieldPaginationStatusAndSort() throws Exception {
        mockMvc.perform(post("/api/v1/beneficiarios")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "pessoaId":0,
                                  "matricula":" ",
                                  "dataAdesao":"2999-01-01"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.pessoaId").exists())
                .andExpect(jsonPath("$.fieldErrors.matricula").exists())
                .andExpect(jsonPath("$.fieldErrors.tipo").exists())
                .andExpect(jsonPath("$.fieldErrors.status").exists())
                .andExpect(jsonPath("$.fieldErrors.dataAdesao").exists());

        mockMvc.perform(post("/api/v1/beneficiarios")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "pessoaId":1,
                                  "matricula":"ABC-123",
                                  "tipo":"TITULAR",
                                  "status":"ATIVO",
                                  "tenantId":"unimed-joinville"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_JSON"));

        mockMvc.perform(put("/api/v1/beneficiarios/10")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUpdateJson(1L, "ABC-123", -1L)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.version").exists());

        mockMvc.perform(put("/api/v1/beneficiarios/10")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "pessoaId":1,
                                  "matricula":"ABC-123",
                                  "tipo":"TITULAR",
                                  "status":"ATIVO"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.version").exists());

        mockMvc.perform(put("/api/v1/beneficiarios/10")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "pessoaId":1,
                                  "matricula":"ABC-123",
                                  "tipo":"TITULAR",
                                  "status":"ATIVO",
                                  "version":0,
                                  "tenantId":"unimed-joinville"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_JSON"));

        for (String invalidEnumBody : List.of(
                validCreateJson(1L, "ABC-123").replace("TITULAR", "DESCONHECIDO"),
                validCreateJson(1L, "ABC-123").replace("ATIVO", "DESCONHECIDO"))) {
            mockMvc.perform(post("/api/v1/beneficiarios")
                            .with(operator(TENANT_A))
                            .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(invalidEnumBody))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_JSON"));
        }

        mockMvc.perform(put("/api/v1/beneficiarios/10")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUpdateJson(1L, "ABC-123", 0L)
                                .replace("2026-01-10", "2999-01-01")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.dataAdesao").exists());

        mockMvc.perform(get("/api/v1/beneficiarios")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .param("page", "-1")
                        .param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.page").exists())
                .andExpect(jsonPath("$.fieldErrors.size").exists());

        mockMvc.perform(get("/api/v1/beneficiarios")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.size").exists());

        mockMvc.perform(get("/api/v1/beneficiarios")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .param("sort", "tenantId,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.sort").exists());

        mockMvc.perform(get("/api/v1/beneficiarios")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .param("sort", "status,sideways"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.sort").exists());

        mockMvc.perform(get("/api/v1/beneficiarios")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .param("status", "DESCONHECIDO"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.status").exists());
    }

    @Test
    void mapsPersonBeneficiaryEnrollmentAndStaleErrors() throws Exception {
        when(pessoaRepository.findById(1L)).thenReturn(Optional.empty());
        mockMvc.perform(post("/api/v1/beneficiarios")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateJson(1L, "ABC-123")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PERSON_NOT_FOUND"));

        when(beneficiarioRepository.findByIdAndTenantId(99L, TENANT_A))
                .thenReturn(Optional.empty());
        mockMvc.perform(get("/api/v1/beneficiarios/99")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .header(CorrelationIdFilter.HEADER_NAME, "beneficiary-not-found-correlation"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("BENEFICIARY_NOT_FOUND"))
                .andExpect(jsonPath("$.correlationId")
                        .value("beneficiary-not-found-correlation"));

        Pessoa pessoa = pessoa(2L, "Maria Oliveira", "10000000280");
        when(pessoaRepository.findById(2L)).thenReturn(Optional.of(pessoa));
        when(beneficiarioRepository.existsByTenantIdAndMatricula(TENANT_A, "ABC-123"))
                .thenReturn(true);
        mockMvc.perform(post("/api/v1/beneficiarios")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .header(CorrelationIdFilter.HEADER_NAME, "enrollment-conflict-correlation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateJson(2L, "ABC-123")))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:problem:matricula-already-exists"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.instance").value("/api/v1/beneficiarios"))
                .andExpect(jsonPath("$.code").value("MATRICULA_ALREADY_EXISTS"))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.correlationId")
                        .value("enrollment-conflict-correlation"));

        Beneficiario changed = beneficiario(
                3L, pessoa, TENANT_A, "CUR-003", StatusBeneficiario.ATIVO, 1L);
        when(beneficiarioRepository.findByIdAndTenantId(3L, TENANT_A))
                .thenReturn(Optional.of(changed));
        mockMvc.perform(put("/api/v1/beneficiarios/3")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUpdateJson(2L, "CUR-003", 0L)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_RESOURCE"));
    }

    @Test
    void pessoaRemovedDuringCreateReturnsSafePersonNotFoundProblem() throws Exception {
        Pessoa pessoa = pessoa(1L, "João da Silva", "10000000108");
        when(pessoaRepository.findById(1L)).thenReturn(Optional.of(pessoa));
        when(beneficiarioRepository.saveAndFlush(any(Beneficiario.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "ORA-02291: FK_BENEFICIARIO_PESSOA"));

        mockMvc.perform(post("/api/v1/beneficiarios")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateJson(1L, "ABC-RACE")))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("PERSON_NOT_FOUND"))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("ORA-02291"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("FK_BENEFICIARIO_PESSOA"))));
    }

    @Test
    void crossTenantIdLooksMissingAndCannotBeChangedOrDeleted() throws Exception {
        when(beneficiarioRepository.findByIdAndTenantId(77L, TENANT_B))
                .thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/beneficiarios/77")
                        .with(operator(TENANT_B))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_B))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("BENEFICIARY_NOT_FOUND"));

        mockMvc.perform(put("/api/v1/beneficiarios/77")
                        .with(operator(TENANT_B))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_B)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUpdateJson(1L, "ABC-123", 0L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("BENEFICIARY_NOT_FOUND"));

        mockMvc.perform(delete("/api/v1/beneficiarios/77")
                        .with(operator(TENANT_B))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_B))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("BENEFICIARY_NOT_FOUND"));

        verify(beneficiarioRepository, never()).saveAndFlush(any(Beneficiario.class));
        verify(beneficiarioRepository, never()).delete(any(Beneficiario.class));
        verifyNoInteractions(pessoaRepository);
    }

    @Test
    void unexpectedFailureReturnsSafeCorrelatedProblem() throws Exception {
        when(beneficiarioRepository.findByIdAndTenantId(500L, TENANT_A))
                .thenThrow(new RuntimeException("oracle-sensitive-detail"));

        mockMvc.perform(get("/api/v1/beneficiarios/500")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A)
                        .header(CorrelationIdFilter.HEADER_NAME, "beneficiary-error-correlation"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string(
                        CorrelationIdFilter.HEADER_NAME, "beneficiary-error-correlation"))
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.correlationId").value("beneficiary-error-correlation"))
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(jsonPath("$.exception").doesNotExist())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("oracle-sensitive-detail"))));
    }

    @Test
    void concurrentDeleteReturnsSafeStaleResourceConflict() throws Exception {
        Beneficiario existing = beneficiario(
                10L,
                pessoa(1L, "João da Silva", "10000000108"),
                TENANT_A,
                "ABC-123",
                StatusBeneficiario.ATIVO,
                0L);
        when(beneficiarioRepository.findByIdAndTenantId(10L, TENANT_A))
                .thenReturn(Optional.of(existing));
        doThrow(new OptimisticLockingFailureException("internal optimistic detail"))
                .when(beneficiarioRepository).flush();

        mockMvc.perform(delete("/api/v1/beneficiarios/10")
                        .with(operator(TENANT_A))
                        .header(TenantContextFilter.TENANT_HEADER, TENANT_A))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("STALE_RESOURCE"))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("internal optimistic detail"))));
    }

    @Test
    @WithMockUser(roles = "GLOBAL_ADMIN")
    void serviceProxyAlsoDeniesNonOperator() {
        BeneficiarioCreateCommand command = new BeneficiarioCreateCommand(
                1L,
                "ABC-123",
                TipoBeneficiario.TITULAR,
                StatusBeneficiario.ATIVO,
                LocalDate.of(2026, 1, 10)
        );

        assertThatThrownBy(() -> beneficiarioService.create(command))
                .isInstanceOf(AccessDeniedException.class);
        verify(beneficiarioRepository, never()).saveAndFlush(any(Beneficiario.class));
    }

    private static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor operator(
            String tenantId
    ) {
        return jwt()
                .jwt(token -> token.claim("tenantIds", List.of(tenantId)))
                .authorities(new SimpleGrantedAuthority("ROLE_TENANT_OPERATOR"));
    }

    private static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor globalAdminOnly(
            String tenantId
    ) {
        return jwt()
                .jwt(token -> token.claim("tenantIds", List.of(tenantId)))
                .authorities(new SimpleGrantedAuthority("ROLE_GLOBAL_ADMIN"));
    }

    private static Pessoa pessoa(Long id, String nome, String cpf) {
        Pessoa pessoa = new Pessoa(nome, cpf, LocalDate.of(1990, 1, 1), "pessoa@example.com");
        ReflectionTestUtils.setField(pessoa, "id", id);
        ReflectionTestUtils.setField(pessoa, "version", 0L);
        ReflectionTestUtils.setField(pessoa, "createdAt", CREATED_AT);
        ReflectionTestUtils.setField(pessoa, "updatedAt", UPDATED_AT);
        return pessoa;
    }

    private static Beneficiario beneficiario(
            Long id,
            Pessoa pessoa,
            String tenantId,
            String matricula,
            StatusBeneficiario status,
            Long version
    ) {
        Beneficiario beneficiario = new Beneficiario(
                pessoa,
                tenantId,
                matricula,
                TipoBeneficiario.TITULAR,
                status,
                LocalDate.of(2026, 1, 10)
        );
        ReflectionTestUtils.setField(beneficiario, "id", id);
        ReflectionTestUtils.setField(beneficiario, "version", version);
        ReflectionTestUtils.setField(beneficiario, "createdAt", CREATED_AT);
        ReflectionTestUtils.setField(beneficiario, "updatedAt", UPDATED_AT);
        return beneficiario;
    }

    private static String validCreateJson(Long pessoaId, String matricula) {
        return """
                {
                  "pessoaId":%d,
                  "matricula":"%s",
                  "tipo":"TITULAR",
                  "status":"ATIVO",
                  "dataAdesao":"2026-01-10"
                }
                """.formatted(pessoaId, matricula);
    }

    private static String validUpdateJson(Long pessoaId, String matricula, Long version) {
        return """
                {
                  "pessoaId":%d,
                  "matricula":"%s",
                  "tipo":"DEPENDENTE",
                  "status":"ATIVO",
                  "dataAdesao":"2026-01-10",
                  "version":%d
                }
                """.formatted(pessoaId, matricula, version);
    }
}
