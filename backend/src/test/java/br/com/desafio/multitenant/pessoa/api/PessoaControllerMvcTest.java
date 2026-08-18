package br.com.desafio.multitenant.pessoa.api;

import br.com.desafio.multitenant.auth.infrastructure.JwtConfiguration;
import br.com.desafio.multitenant.auth.infrastructure.ProblemAccessDeniedHandler;
import br.com.desafio.multitenant.auth.infrastructure.ProblemAuthenticationEntryPoint;
import br.com.desafio.multitenant.beneficiario.infrastructure.BeneficiarioRepository;
import br.com.desafio.multitenant.pessoa.application.PessoaCreateCommand;
import br.com.desafio.multitenant.pessoa.application.PessoaService;
import br.com.desafio.multitenant.pessoa.application.PessoaUpdateCommand;
import br.com.desafio.multitenant.pessoa.domain.Pessoa;
import br.com.desafio.multitenant.pessoa.infrastructure.PessoaMethodSecurityConfiguration;
import br.com.desafio.multitenant.pessoa.infrastructure.PessoaRepository;
import br.com.desafio.multitenant.shared.config.SecurityConfiguration;
import br.com.desafio.multitenant.shared.error.GlobalExceptionHandler;
import br.com.desafio.multitenant.shared.error.ProblemDetailsFactory;
import br.com.desafio.multitenant.shared.error.ProblemResponseWriter;
import br.com.desafio.multitenant.shared.web.CorrelationIdFilter;
import br.com.desafio.multitenant.tenant.infrastructure.TenantContextFilter;
import br.com.desafio.multitenant.tenant.infrastructure.TenantContextFilterRegistration;
import br.com.desafio.multitenant.tenant.infrastructure.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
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
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.isNull;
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

@WebMvcTest(controllers = PessoaController.class)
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
        PessoaService.class
})
@ActiveProfiles("test")
class PessoaControllerMvcTest {

    private static final OffsetDateTime CREATED_AT =
            OffsetDateTime.of(2026, 8, 18, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final OffsetDateTime UPDATED_AT = CREATED_AT.plusMinutes(5);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PessoaService pessoaService;

    @MockitoBean
    private PessoaRepository pessoaRepository;

    @MockitoBean
    private BeneficiarioRepository beneficiarioRepository;

    @MockitoBean
    private TenantRepository tenantRepository;

    @BeforeEach
    void persistSavedPessoaMetadata() {
        when(pessoaRepository.saveAndFlush(any(Pessoa.class))).thenAnswer(invocation -> {
            Pessoa pessoa = invocation.getArgument(0);
            if (pessoa.getId() == null) {
                ReflectionTestUtils.setField(pessoa, "id", 25L);
                ReflectionTestUtils.setField(pessoa, "version", 0L);
                ReflectionTestUtils.setField(pessoa, "createdAt", CREATED_AT);
            }
            ReflectionTestUtils.setField(pessoa, "updatedAt", UPDATED_AT);
            return pessoa;
        });
    }

    @Test
    void requiresAuthenticationForReadsAndWrites() throws Exception {
        mockMvc.perform(get("/api/v1/pessoas"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));

        mockMvc.perform(post("/api/v1/pessoas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateJson()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));

        mockMvc.perform(get("/api/v1/pessoas/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"))
                .andExpect(jsonPath("$.correlationId").exists());

        mockMvc.perform(put("/api/v1/pessoas/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUpdateJson(0)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"))
                .andExpect(jsonPath("$.correlationId").exists());

        mockMvc.perform(delete("/api/v1/pessoas/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"))
                .andExpect(jsonPath("$.correlationId").exists());
    }

    @Test
    void tenantOperatorCanReadWithoutTenantHeaderButCannotWrite() throws Exception {
        Pessoa pessoa = pessoa(1L, "João da Silva", "10000000108", 0L);
        when(pessoaRepository.findAllWithFilters(isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(pessoa), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/pessoas").with(operator()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].tenantId").doesNotExist());

        var defaultPageable = org.mockito.ArgumentCaptor.forClass(Pageable.class);
        verify(pessoaRepository).findAllWithFilters(isNull(), isNull(), defaultPageable.capture());
        assertThat(defaultPageable.getValue().getPageNumber()).isZero();
        assertThat(defaultPageable.getValue().getPageSize()).isEqualTo(20);
        assertThat(defaultPageable.getValue().getSort().getOrderFor("nome").isAscending()).isTrue();
        assertThat(defaultPageable.getValue().getSort().getOrderFor("id").isAscending()).isTrue();

        mockMvc.perform(post("/api/v1/pessoas")
                        .with(operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateJson()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(put("/api/v1/pessoas/1")
                        .with(operator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUpdateJson(0)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
                .andExpect(jsonPath("$.correlationId").exists());
        mockMvc.perform(delete("/api/v1/pessoas/1").with(operator()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
                .andExpect(jsonPath("$.correlationId").exists());

        verify(pessoaRepository, never()).saveAndFlush(any(Pessoa.class));
        verify(pessoaRepository, never()).delete(any(Pessoa.class));
    }

    @Test
    @WithMockUser(roles = "TENANT_OPERATOR")
    void serviceProxyAlsoDeniesPessoaWriteForTenantOperator() {
        PessoaCreateCommand command = new PessoaCreateCommand(
                "João da Silva",
                "10000000108",
                LocalDate.of(1990, 1, 1),
                "joao@example.com"
        );

        assertThatThrownBy(() -> pessoaService.create(command))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> pessoaService.update(
                1L,
                new PessoaUpdateCommand("Maria", "52998224725", null, null, 0L)))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> pessoaService.delete(1L))
                .isInstanceOf(AccessDeniedException.class);
        verify(pessoaRepository, never()).saveAndFlush(any(Pessoa.class));
    }

    @Test
    void globalAdminCanCreateUpdateAndDeleteWithExpectedHttpSemantics() throws Exception {
        Pessoa existing = pessoa(1L, "João da Silva", "10000000108", 0L);
        when(pessoaRepository.existsByCpf("10000000108")).thenReturn(false);
        when(pessoaRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(pessoaRepository.existsByCpfAndIdNot("10000000280", 1L)).thenReturn(false);
        when(beneficiarioRepository.existsByPessoaId(1L)).thenReturn(false);

        mockMvc.perform(post("/api/v1/pessoas")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateJson()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/pessoas/25"))
                .andExpect(jsonPath("$.id").value(25))
                .andExpect(jsonPath("$.cpf").value("10000000108"))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.tenantId").doesNotExist());

        mockMvc.perform(put("/api/v1/pessoas/1")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nome":"Maria Oliveira",
                                  "cpf":"100.000.002-80",
                                  "dataNascimento":"1990-01-01",
                                  "email":"maria@example.com",
                                  "version":0
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nome").value("Maria Oliveira"))
                .andExpect(jsonPath("$.cpf").value("10000000280"));

        mockMvc.perform(delete("/api/v1/pessoas/1").with(admin()))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(pessoaRepository).delete(existing);
    }

    @Test
    void acceptsCreateAndUpdateValuesWhoseNormalizedLengthIsAtTheLimit() throws Exception {
        String normalizedName = "a".repeat(150);
        String rawName = "  " + normalizedName + "  ";
        Pessoa existing = pessoa(1L, "Nome anterior", "10000000108", 0L);
        when(pessoaRepository.findById(1L)).thenReturn(Optional.of(existing));

        String createJson = """
                {
                  "nome":"%s",
                  "cpf":" 100.000.001-08 ",
                  "dataNascimento":"1990-01-01",
                  "email":" pessoa@example.com "
                }
                """.formatted(rawName);

        mockMvc.perform(post("/api/v1/pessoas")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value(normalizedName))
                .andExpect(jsonPath("$.cpf").value("10000000108"))
                .andExpect(jsonPath("$.email").value("pessoa@example.com"));

        String updateJson = """
                {
                  "nome":"%s",
                  "cpf":" 100.000.001-08 ",
                  "dataNascimento":"1990-01-01",
                  "email":" pessoa.atualizada@example.com ",
                  "version":0
                }
                """.formatted(rawName);

        mockMvc.perform(put("/api/v1/pessoas/1")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value(normalizedName))
                .andExpect(jsonPath("$.cpf").value("10000000108"))
                .andExpect(jsonPath("$.email").value("pessoa.atualizada@example.com"));
    }

    @Test
    void authenticatedUserCanFindPessoaByIdWithoutTenantHeader() throws Exception {
        Pessoa pessoa = pessoa(1L, "João da Silva", "10000000108", 0L);
        when(pessoaRepository.findById(1L)).thenReturn(Optional.of(pessoa));

        mockMvc.perform(get("/api/v1/pessoas/1").with(operator()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nome").value("João da Silva"))
                .andExpect(jsonPath("$.cpf").value("10000000108"))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.tenantId").doesNotExist());
    }

    @Test
    void tenantHeaderDoesNotChangePessoaGlobalResultOrConsultTenantRepository() throws Exception {
        Pessoa pessoa = pessoa(1L, "João da Silva", "10000000108", 0L);
        when(pessoaRepository.findById(1L)).thenReturn(Optional.of(pessoa));

        mockMvc.perform(get("/api/v1/pessoas/1")
                        .with(operator())
                        .header(TenantContextFilter.TENANT_HEADER, "unimed-joinville"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.cpf").value("10000000108"))
                .andExpect(jsonPath("$.tenantId").doesNotExist());

        verifyNoInteractions(tenantRepository);
    }

    @Test
    void listsWithStandardPaginationFiltersAndDeterministicSort() throws Exception {
        Pessoa pessoa = pessoa(1L, "João da Silva", "10000000108", 0L);
        Pessoa outraPessoa = pessoa(2L, "Maria Oliveira", "10000000280", 0L);
        when(pessoaRepository.findAllWithFilters(any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(pessoa, outraPessoa), PageRequest.of(1, 5), 7));

        mockMvc.perform(get("/api/v1/pessoas")
                        .with(operator())
                        .param("page", "1")
                        .param("size", "5")
                        .param("nome", "  joão  ")
                        .param("cpf", "100.000")
                        .param("sort", "cpf,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.totalElements").value(7))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.last").value(true));

        var pageableCaptor = org.mockito.ArgumentCaptor.forClass(Pageable.class);
        verify(pessoaRepository).findAllWithFilters(
                org.mockito.ArgumentMatchers.eq("joão"),
                org.mockito.ArgumentMatchers.eq("100000"),
                pageableCaptor.capture());
        Pageable pageable = pageableCaptor.getValue();
        assertThat(pageable.getPageNumber()).isEqualTo(1);
        assertThat(pageable.getPageSize()).isEqualTo(5);
        assertThat(pageable.getSort().getOrderFor("cpf").getDirection().isDescending()).isTrue();
        assertThat(pageable.getSort().getOrderFor("id").getDirection().isAscending()).isTrue();
    }

    @Test
    void validatesPessoaFilterLimitsAfterTrimming() throws Exception {
        String normalizedName = "a".repeat(150);
        String rawName = "  " + normalizedName + "  ";
        when(pessoaRepository.findAllWithFilters(
                org.mockito.ArgumentMatchers.eq(normalizedName),
                org.mockito.ArgumentMatchers.eq("10000000108"),
                any(Pageable.class)))
                .thenAnswer(invocation -> new PageImpl<>(
                        List.of(), invocation.getArgument(2), 0));

        mockMvc.perform(get("/api/v1/pessoas")
                        .with(operator())
                        .param("nome", rawName)
                        .param("cpf", " 100.000.001-08 "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20));

        verify(pessoaRepository).findAllWithFilters(
                org.mockito.ArgumentMatchers.eq(normalizedName),
                org.mockito.ArgumentMatchers.eq("10000000108"),
                any(Pageable.class));

        mockMvc.perform(get("/api/v1/pessoas")
                        .with(operator())
                        .param("nome", "  " + "a".repeat(151) + "  "))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.nome")
                        .value("Filtro de nome deve possuir no máximo 150 caracteres"));
    }

    @Test
    void rejectsInvalidBodyUnknownTenantAndInvalidPaginationAsProblemDetails() throws Exception {
        mockMvc.perform(post("/api/v1/pessoas")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nome":"",
                                  "cpf":"",
                                  "dataNascimento":"2999-01-01",
                                  "email":"email-invalido"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.nome").exists())
                .andExpect(jsonPath("$.fieldErrors.cpf").exists())
                .andExpect(jsonPath("$.fieldErrors.dataNascimento").exists());

        mockMvc.perform(post("/api/v1/pessoas")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nome":"João da Silva",
                                  "cpf":"10000000108",
                                  "email":"email-invalido"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.email").exists());

        mockMvc.perform(post("/api/v1/pessoas")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nome":"João da Silva",
                                  "cpf":"10000000108",
                                  "tenantId":"unimed-curitiba"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_JSON"));

        mockMvc.perform(get("/api/v1/pessoas")
                        .with(operator())
                        .param("page", "-1")
                        .param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.page").exists())
                .andExpect(jsonPath("$.fieldErrors.size").exists());

        mockMvc.perform(put("/api/v1/pessoas/1")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nome":"João da Silva",
                                  "cpf":"10000000108"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.version").exists());

        mockMvc.perform(put("/api/v1/pessoas/1")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUpdateJson(-1)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.version")
                        .value("Versão não pode ser negativa"));

        mockMvc.perform(get("/api/v1/pessoas/0").with(operator()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void acceptsMaximumPageSizeAndRejectsInvalidCpfAndSortFromServiceDefense() throws Exception {
        when(pessoaRepository.findAllWithFilters(isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 100), 0));

        mockMvc.perform(get("/api/v1/pessoas")
                        .with(operator())
                        .param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));

        mockMvc.perform(post("/api/v1/pessoas")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"João da Silva","cpf":"11111111111"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.cpf").exists());

        mockMvc.perform(get("/api/v1/pessoas")
                        .with(operator())
                        .param("sort", "email,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.sort").exists());

        mockMvc.perform(get("/api/v1/pessoas")
                        .with(operator())
                        .param("sort", "nome,sideways"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.sort")
                        .value("Direção deve ser asc ou desc"));
    }

    @Test
    void rejectsZeroNegativeAndAboveMaximumPageSizes() throws Exception {
        for (String invalidSize : List.of("0", "-1", "101")) {
            mockMvc.perform(get("/api/v1/pessoas")
                            .with(operator())
                            .param("size", invalidSize))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(
                            MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.fieldErrors.size").exists());
        }
    }

    @Test
    void mapsNotFoundDuplicateCpfPersonInUseAndStaleVersion() throws Exception {
        when(pessoaRepository.findById(99L)).thenReturn(Optional.empty());
        mockMvc.perform(get("/api/v1/pessoas/99").with(operator()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PERSON_NOT_FOUND"));

        when(pessoaRepository.existsByCpf("10000000108")).thenReturn(true);
        mockMvc.perform(post("/api/v1/pessoas")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateJson()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CPF_ALREADY_EXISTS"));

        Pessoa referenced = pessoa(2L, "Maria Oliveira", "10000000280", 0L);
        when(pessoaRepository.findById(2L)).thenReturn(Optional.of(referenced));
        when(beneficiarioRepository.existsByPessoaId(2L)).thenReturn(true);
        mockMvc.perform(delete("/api/v1/pessoas/2").with(admin()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PERSON_IN_USE"));

        Pessoa changed = pessoa(3L, "Ana Souza", "10000000361", 1L);
        when(pessoaRepository.findById(3L)).thenReturn(Optional.of(changed));
        mockMvc.perform(put("/api/v1/pessoas/3")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUpdateJson(0)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_RESOURCE"));
    }

    @Test
    void translatesDatabaseRacesWithoutLeakingOracleOrConstraintDetails() throws Exception {
        when(pessoaRepository.saveAndFlush(any(Pessoa.class))).thenThrow(
                new DataIntegrityViolationException(
                        "ORA-00001: UK_PESSOA_CPF violated; sensitive SQL"));

        mockMvc.perform(post("/api/v1/pessoas")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateJson()))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("CPF_ALREADY_EXISTS"))
                .andExpect(jsonPath("$.correlationId").exists())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("ORA-00001"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("UK_PESSOA_CPF"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("sensitive SQL"))));

        Pessoa deletable = pessoa(4L, "Pessoa corrida FK", "10000000442", 0L);
        when(pessoaRepository.findById(4L)).thenReturn(Optional.of(deletable));
        when(beneficiarioRepository.existsByPessoaId(4L)).thenReturn(false);
        doThrow(new DataIntegrityViolationException(
                "ORA-02292: FK_BENEFICIARIO_PESSOA violated; sensitive SQL"))
                .when(pessoaRepository).flush();

        mockMvc.perform(delete("/api/v1/pessoas/4").with(admin()))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("PERSON_IN_USE"))
                .andExpect(jsonPath("$.correlationId").exists())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("ORA-02292"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("FK_BENEFICIARIO_PESSOA"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("sensitive SQL"))));
    }

    @Test
    void concurrentDeleteReturnsSafeStaleResourceConflict() throws Exception {
        Pessoa deletable = pessoa(5L, "Pessoa concorrente", "10000000523", 0L);
        when(pessoaRepository.findById(5L)).thenReturn(Optional.of(deletable));
        when(beneficiarioRepository.existsByPessoaId(5L)).thenReturn(false);
        doThrow(new OptimisticLockingFailureException("internal optimistic detail"))
                .when(pessoaRepository).flush();

        mockMvc.perform(delete("/api/v1/pessoas/5")
                        .with(admin())
                        .header(CorrelationIdFilter.HEADER_NAME, "pessoa-delete-stale"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("STALE_RESOURCE"))
                .andExpect(jsonPath("$.correlationId").value("pessoa-delete-stale"))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("internal optimistic detail"))));
    }

    @Test
    void propagatesCorrelationIdOnPessoaProblem() throws Exception {
        when(pessoaRepository.findById(anyLong())).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/pessoas/404")
                        .with(operator())
                        .header(CorrelationIdFilter.HEADER_NAME, "pessoa-mvc-correlation"))
                .andExpect(status().isNotFound())
                .andExpect(header().string(
                        CorrelationIdFilter.HEADER_NAME,
                        "pessoa-mvc-correlation"))
                .andExpect(jsonPath("$.correlationId").value("pessoa-mvc-correlation"));
    }

    @Test
    void unexpectedFailureReturnsSafeCorrelatedProblemWithoutInternalDetails() throws Exception {
        when(pessoaRepository.findById(500L))
                .thenThrow(new RuntimeException("internal-sensitive-detail"));

        mockMvc.perform(get("/api/v1/pessoas/500")
                        .with(operator())
                        .header(CorrelationIdFilter.HEADER_NAME, "pessoa-unexpected-correlation"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string(
                        CorrelationIdFilter.HEADER_NAME,
                        "pessoa-unexpected-correlation"))
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.detail")
                        .value("Ocorreu um erro inesperado. Tente novamente mais tarde."))
                .andExpect(jsonPath("$.correlationId")
                        .value("pessoa-unexpected-correlation"))
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(jsonPath("$.exception").doesNotExist())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("internal-sensitive-detail"))));
    }

    private static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor admin() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_GLOBAL_ADMIN"));
    }

    private static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor operator() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_TENANT_OPERATOR"));
    }

    private static Pessoa pessoa(Long id, String nome, String cpf, Long version) {
        Pessoa pessoa = new Pessoa(nome, cpf, LocalDate.of(1990, 1, 1), "pessoa@example.com");
        ReflectionTestUtils.setField(pessoa, "id", id);
        ReflectionTestUtils.setField(pessoa, "version", version);
        ReflectionTestUtils.setField(pessoa, "createdAt", CREATED_AT);
        ReflectionTestUtils.setField(pessoa, "updatedAt", UPDATED_AT);
        return pessoa;
    }

    private static String validCreateJson() {
        return """
                {
                  "nome":"João da Silva",
                  "cpf":"100.000.001-08",
                  "dataNascimento":"1990-01-01",
                  "email":"joao@example.com"
                }
                """;
    }

    private static String validUpdateJson(long version) {
        return """
                {
                  "nome":"João da Silva",
                  "cpf":"10000000108",
                  "dataNascimento":"1990-01-01",
                  "email":"joao@example.com",
                  "version":%d
                }
                """.formatted(version);
    }
}
