package br.com.desafio.multitenant.beneficiario.application;

import br.com.desafio.multitenant.beneficiario.domain.Beneficiario;
import br.com.desafio.multitenant.beneficiario.domain.StatusBeneficiario;
import br.com.desafio.multitenant.beneficiario.domain.TipoBeneficiario;
import br.com.desafio.multitenant.beneficiario.infrastructure.BeneficiarioRepository;
import br.com.desafio.multitenant.pessoa.application.PessoaNotFoundException;
import br.com.desafio.multitenant.pessoa.application.StaleResourceException;
import br.com.desafio.multitenant.pessoa.domain.Pessoa;
import br.com.desafio.multitenant.pessoa.infrastructure.PessoaRepository;
import br.com.desafio.multitenant.tenant.infrastructure.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BeneficiarioServiceTest {

    private static final String TENANT_A = "unimed-curitiba";
    private static final String TENANT_B = "unimed-florianopolis";
    private static final Long BENEFICIARIO_ID = 43L;
    private static final Long PESSOA_ID = 25L;
    private static final Long OTHER_PESSOA_ID = 26L;
    private static final Long VERSION = 3L;
    private static final OffsetDateTime TIMESTAMP = OffsetDateTime.of(
            2026, 8, 18, 12, 0, 0, 0, ZoneOffset.UTC);

    @Mock
    private BeneficiarioRepository beneficiarioRepository;

    @Mock
    private PessoaRepository pessoaRepository;

    private BeneficiarioService beneficiarioService;

    @BeforeEach
    void setUp() {
        beneficiarioService = new BeneficiarioService(
                beneficiarioRepository, pessoaRepository);
    }

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void everyOperationRequiresTenantContextBeforeRepositoryAccess() {
        assertThatThrownBy(() -> beneficiarioService.create(validCreateCommand()))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> beneficiarioService.findAll(defaultSearch()))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> beneficiarioService.findById(BENEFICIARIO_ID))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> beneficiarioService.update(
                BENEFICIARIO_ID, validUpdateCommand(VERSION)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> beneficiarioService.delete(BENEFICIARIO_ID))
                .isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(beneficiarioRepository, pessoaRepository);
    }

    @Test
    void createsWithTenantFromContextAndNormalizedEnrollment() {
        selectTenant(TENANT_A);
        Pessoa pessoa = pessoa(PESSOA_ID, "João da Silva", "10000000108");
        when(pessoaRepository.findById(PESSOA_ID)).thenReturn(Optional.of(pessoa));
        when(beneficiarioRepository.saveAndFlush(any(Beneficiario.class)))
                .thenAnswer(invocation -> {
                    Beneficiario beneficiario = invocation.getArgument(0);
                    setPersistenceFields(beneficiario, BENEFICIARIO_ID, 0L);
                    return beneficiario;
                });

        BeneficiarioResult result = beneficiarioService.create(new BeneficiarioCreateCommand(
                PESSOA_ID,
                "  abc-123  ",
                TipoBeneficiario.TITULAR,
                StatusBeneficiario.ATIVO,
                LocalDate.of(2026, 1, 10)));

        ArgumentCaptor<Beneficiario> captor = ArgumentCaptor.forClass(Beneficiario.class);
        verify(beneficiarioRepository).existsByTenantIdAndMatricula(TENANT_A, "ABC-123");
        verify(beneficiarioRepository).saveAndFlush(captor.capture());
        Beneficiario saved = captor.getValue();
        assertThat(saved.getTenantId()).isEqualTo(TENANT_A);
        assertThat(saved.getMatricula()).isEqualTo("ABC-123");
        assertThat(result.id()).isEqualTo(BENEFICIARIO_ID);
        assertThat(result.pessoa())
                .extracting(
                        BeneficiarioPessoaResult::id,
                        BeneficiarioPessoaResult::nome,
                        BeneficiarioPessoaResult::cpf)
                .containsExactly(PESSOA_ID, "João da Silva", "10000000108");
    }

    @Test
    void allowsNullDataAdesao() {
        selectTenant(TENANT_A);
        Pessoa pessoa = pessoa(PESSOA_ID, "João da Silva", "10000000108");
        when(pessoaRepository.findById(PESSOA_ID)).thenReturn(Optional.of(pessoa));
        when(beneficiarioRepository.saveAndFlush(any(Beneficiario.class)))
                .thenAnswer(invocation -> {
                    Beneficiario beneficiario = invocation.getArgument(0);
                    setPersistenceFields(beneficiario, BENEFICIARIO_ID, 0L);
                    return beneficiario;
                });

        BeneficiarioResult result = beneficiarioService.create(
                new BeneficiarioCreateCommand(
                        PESSOA_ID,
                        "ABC-NULL-DATE",
                        TipoBeneficiario.TITULAR,
                        StatusBeneficiario.ATIVO,
                        null));

        assertThat(result.dataAdesao()).isNull();
    }

    @Test
    void sameEnrollmentCanBeCreatedInAnotherTenant() {
        selectTenant(TENANT_B);
        Pessoa pessoa = pessoa(PESSOA_ID, "João da Silva", "10000000108");
        when(pessoaRepository.findById(PESSOA_ID)).thenReturn(Optional.of(pessoa));
        when(beneficiarioRepository.saveAndFlush(any(Beneficiario.class)))
                .thenAnswer(invocation -> {
                    Beneficiario beneficiario = invocation.getArgument(0);
                    setPersistenceFields(beneficiario, 44L, 0L);
                    return beneficiario;
                });

        BeneficiarioResult result = beneficiarioService.create(validCreateCommand());

        verify(beneficiarioRepository)
                .existsByTenantIdAndMatricula(TENANT_B, "ABC-123");
        assertThat(result.id()).isEqualTo(44L);
    }

    @Test
    void rejectsDuplicateEnrollmentInSelectedTenantBeforeSaving() {
        selectTenant(TENANT_A);
        when(pessoaRepository.findById(PESSOA_ID))
                .thenReturn(Optional.of(pessoa(PESSOA_ID, "João", "10000000108")));
        when(beneficiarioRepository.existsByTenantIdAndMatricula(TENANT_A, "ABC-123"))
                .thenReturn(true);

        assertThatThrownBy(() -> beneficiarioService.create(validCreateCommand()))
                .isInstanceOf(MatriculaAlreadyExistsException.class);
        verify(beneficiarioRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsMissingPessoaWithoutPersistingBeneficiary() {
        selectTenant(TENANT_A);
        when(pessoaRepository.findById(PESSOA_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> beneficiarioService.create(validCreateCommand()))
                .isInstanceOf(PessoaNotFoundException.class)
                .hasMessageContaining(PESSOA_ID.toString());
        verifyNoInteractions(beneficiarioRepository);
    }

    @Test
    void reportsAllInvalidCreationFieldsBeforeRepositoryAccess() {
        selectTenant(TENANT_A);
        BeneficiarioCreateCommand command = new BeneficiarioCreateCommand(
                0L, " ", null, null, LocalDate.now().plusDays(1));

        assertThatThrownBy(() -> beneficiarioService.create(command))
                .isInstanceOfSatisfying(InvalidBeneficiarioDataException.class, exception ->
                        assertThat(exception.getFieldErrors())
                                .containsKeys(
                                        "pessoaId", "matricula", "tipo", "status", "dataAdesao"));
        verifyNoInteractions(beneficiarioRepository, pessoaRepository);
    }

    @Test
    void translatesUniqueConstraintRaceOnCreate() {
        preparePessoaForWrite(PESSOA_ID);
        when(beneficiarioRepository.saveAndFlush(any(Beneficiario.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "ORA-00001: UK_BENEFICIARIO_TENANT_MATRICULA"));

        assertThatThrownBy(() -> beneficiarioService.create(validCreateCommand()))
                .isInstanceOf(MatriculaAlreadyExistsException.class);
    }

    @Test
    void translatesPessoaForeignKeyRaceOnCreate() {
        preparePessoaForWrite(PESSOA_ID);
        when(beneficiarioRepository.saveAndFlush(any(Beneficiario.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "ORA-02291: FK_BENEFICIARIO_PESSOA"));

        assertThatThrownBy(() -> beneficiarioService.create(validCreateCommand()))
                .isInstanceOf(PessoaNotFoundException.class)
                .hasMessageContaining(PESSOA_ID.toString());
    }

    @Test
    void doesNotMislabelUnknownIntegrityFailure() {
        preparePessoaForWrite(PESSOA_ID);
        DataIntegrityViolationException failure =
                new DataIntegrityViolationException("CK_BENEFICIARIO_STATUS");
        when(beneficiarioRepository.saveAndFlush(any(Beneficiario.class))).thenThrow(failure);

        assertThatThrownBy(() -> beneficiarioService.create(validCreateCommand()))
                .isSameAs(failure);
    }

    @Test
    void findsByIdOnlyInsideSelectedTenantAndMapsPessoa() {
        selectTenant(TENANT_A);
        Beneficiario beneficiario = persistedBeneficiario(TENANT_A);
        when(beneficiarioRepository.findByIdAndTenantId(BENEFICIARIO_ID, TENANT_A))
                .thenReturn(Optional.of(beneficiario));

        BeneficiarioResult result = beneficiarioService.findById(BENEFICIARIO_ID);

        assertThat(result.id()).isEqualTo(BENEFICIARIO_ID);
        assertThat(result.pessoa().id()).isEqualTo(PESSOA_ID);
        assertThat(result.matricula()).isEqualTo("ABC-123");
        verify(beneficiarioRepository).findByIdAndTenantId(BENEFICIARIO_ID, TENANT_A);
    }

    @Test
    void crossTenantFindLooksNotFoundAndNeverFallsBackToUnscopedRead() {
        selectTenant(TENANT_B);
        when(beneficiarioRepository.findByIdAndTenantId(BENEFICIARIO_ID, TENANT_B))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> beneficiarioService.findById(BENEFICIARIO_ID))
                .isInstanceOf(BeneficiarioNotFoundException.class);
        verify(beneficiarioRepository).findByIdAndTenantId(BENEFICIARIO_ID, TENANT_B);
        verifyNoInteractions(pessoaRepository);
    }

    @Test
    void listsWithSelectedTenantNormalizedFiltersPaginationAndWhitelistedSort() {
        selectTenant(TENANT_A);
        Beneficiario beneficiario = persistedBeneficiario(TENANT_A);
        when(beneficiarioRepository.findAllByTenantWithFilters(
                any(), any(), any(), any(), any()))
                .thenAnswer(invocation -> new PageImpl<>(
                        List.of(beneficiario), invocation.getArgument(4), 31));

        Page<BeneficiarioResult> result = beneficiarioService.findAll(
                new BeneficiarioSearchCriteria(
                        2,
                        10,
                        "  joão  ",
                        StatusBeneficiario.ATIVO,
                        "  abc-1  ",
                        "createdAt,desc"));

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(beneficiarioRepository).findAllByTenantWithFilters(
                eq(TENANT_A),
                eq("joão"),
                eq(StatusBeneficiario.ATIVO),
                eq("ABC-1"),
                pageableCaptor.capture());
        Pageable pageable = pageableCaptor.getValue();
        assertThat(pageable.getPageNumber()).isEqualTo(2);
        assertThat(pageable.getPageSize()).isEqualTo(10);
        assertThat(pageable.getSort().getOrderFor("createdAt").getDirection())
                .isEqualTo(Sort.Direction.DESC);
        assertThat(pageable.getSort().getOrderFor("id").getDirection())
                .isEqualTo(Sort.Direction.ASC);
        assertThat(result.getContent()).hasSize(1);
    }

    @ParameterizedTest
    @CsvSource({
            "nome,pessoa.nome",
            "matricula,matricula",
            "status,status",
            "dataAdesao,dataAdesao",
            "createdAt,createdAt"
    })
    void acceptsExactlyTheFiveDocumentedSortFields(
            String apiField,
            String entityProperty
    ) {
        selectTenant(TENANT_A);
        when(beneficiarioRepository.findAllByTenantWithFilters(
                any(), any(), any(), any(), any())).thenReturn(Page.empty());

        beneficiarioService.findAll(new BeneficiarioSearchCriteria(
                0, 20, null, null, null, apiField + ",desc"));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(beneficiarioRepository).findAllByTenantWithFilters(
                eq(TENANT_A), isNull(), isNull(), isNull(), captor.capture());
        assertThat(captor.getValue().getSort().getOrderFor(entityProperty).getDirection())
                .isEqualTo(Sort.Direction.DESC);
        assertThat(captor.getValue().getSort().getOrderFor("id").getDirection())
                .isEqualTo(Sort.Direction.ASC);
    }

    @Test
    void blankFiltersAreIgnoredAndDefaultSortIsDeterministic() {
        selectTenant(TENANT_B);
        when(beneficiarioRepository.findAllByTenantWithFilters(
                any(), any(), any(), any(), any())).thenReturn(Page.empty());

        beneficiarioService.findAll(new BeneficiarioSearchCriteria(
                0, 20, "  ", null, "  ", null));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(beneficiarioRepository).findAllByTenantWithFilters(
                eq(TENANT_B), isNull(), isNull(), isNull(), captor.capture());
        assertThat(captor.getValue().getSort().getOrderFor("pessoa.nome").getDirection())
                .isEqualTo(Sort.Direction.ASC);
        assertThat(captor.getValue().getSort().getOrderFor("id").getDirection())
                .isEqualTo(Sort.Direction.ASC);
    }

    @Test
    void rejectsInvalidPaginationFiltersAndSortBeforeQuerying() {
        selectTenant(TENANT_A);
        BeneficiarioSearchCriteria criteria = new BeneficiarioSearchCriteria(
                -1,
                101,
                "x".repeat(151),
                null,
                "a".repeat(65),
                "pessoa,sideways");

        assertThatThrownBy(() -> beneficiarioService.findAll(criteria))
                .isInstanceOfSatisfying(InvalidBeneficiarioDataException.class, exception ->
                        assertThat(exception.getFieldErrors())
                                .containsKeys("page", "size", "nome", "matricula", "sort"));
        verifyNoInteractions(beneficiarioRepository, pessoaRepository);
    }

    @Test
    void rejectsInvalidDirectionEvenForAllowedSortField() {
        selectTenant(TENANT_A);

        assertThatThrownBy(() -> beneficiarioService.findAll(
                new BeneficiarioSearchCriteria(
                        0, 20, null, null, null, "status,sideways")))
                .isInstanceOfSatisfying(InvalidBeneficiarioDataException.class, exception ->
                        assertThat(exception.getFieldErrors()).containsKey("sort"));
        verifyNoInteractions(beneficiarioRepository);
    }

    @Test
    void updateKeepsTenantImmutableAndReturnsVersionIncrementedByFlush() {
        selectTenant(TENANT_A);
        Beneficiario beneficiario = persistedBeneficiario(TENANT_A);
        Pessoa replacement = pessoa(OTHER_PESSOA_ID, "Maria Oliveira", "10000000280");
        when(beneficiarioRepository.findByIdAndTenantId(BENEFICIARIO_ID, TENANT_A))
                .thenReturn(Optional.of(beneficiario));
        when(pessoaRepository.findById(OTHER_PESSOA_ID)).thenReturn(Optional.of(replacement));
        when(beneficiarioRepository.saveAndFlush(beneficiario)).thenAnswer(invocation -> {
            ReflectionTestUtils.setField(beneficiario, "version", VERSION + 1);
            ReflectionTestUtils.setField(beneficiario, "updatedAt", TIMESTAMP.plusMinutes(1));
            return beneficiario;
        });

        BeneficiarioResult result = beneficiarioService.update(
                BENEFICIARIO_ID,
                new BeneficiarioUpdateCommand(
                        OTHER_PESSOA_ID,
                        "  new-999  ",
                        TipoBeneficiario.DEPENDENTE,
                        StatusBeneficiario.INATIVO,
                        LocalDate.of(2026, 2, 1),
                        VERSION));

        verify(beneficiarioRepository).findByIdAndTenantId(BENEFICIARIO_ID, TENANT_A);
        verify(beneficiarioRepository).existsByTenantIdAndMatriculaAndIdNot(
                TENANT_A, "NEW-999", BENEFICIARIO_ID);
        verify(beneficiarioRepository).saveAndFlush(beneficiario);
        assertThat(beneficiario.getTenantId()).isEqualTo(TENANT_A);
        assertThat(result.version()).isEqualTo(VERSION + 1);
        assertThat(result.pessoa().id()).isEqualTo(OTHER_PESSOA_ID);
        assertThat(result.matricula()).isEqualTo("NEW-999");
    }

    @Test
    void staleVersionIsRejectedBeforeMutationOrPessoaLookup() {
        selectTenant(TENANT_A);
        Beneficiario beneficiario = persistedBeneficiario(TENANT_A);
        when(beneficiarioRepository.findByIdAndTenantId(BENEFICIARIO_ID, TENANT_A))
                .thenReturn(Optional.of(beneficiario));

        assertThatThrownBy(() -> beneficiarioService.update(
                BENEFICIARIO_ID,
                new BeneficiarioUpdateCommand(
                        OTHER_PESSOA_ID,
                        "NEW-999",
                        TipoBeneficiario.DEPENDENTE,
                        StatusBeneficiario.INATIVO,
                        null,
                        VERSION - 1)))
                .isInstanceOf(StaleResourceException.class);

        assertThat(beneficiario.getMatricula()).isEqualTo("ABC-123");
        assertThat(beneficiario.getTenantId()).isEqualTo(TENANT_A);
        verifyNoInteractions(pessoaRepository);
        verify(beneficiarioRepository, never())
                .existsByTenantIdAndMatriculaAndIdNot(any(), any(), any());
        verify(beneficiarioRepository, never()).saveAndFlush(any());
    }

    @Test
    void missingVersionIsValidationErrorBeforeMutation() {
        selectTenant(TENANT_A);
        Beneficiario beneficiario = persistedBeneficiario(TENANT_A);
        when(beneficiarioRepository.findByIdAndTenantId(BENEFICIARIO_ID, TENANT_A))
                .thenReturn(Optional.of(beneficiario));

        assertThatThrownBy(() -> beneficiarioService.update(
                BENEFICIARIO_ID, validUpdateCommand(null)))
                .isInstanceOfSatisfying(InvalidBeneficiarioDataException.class, exception ->
                        assertThat(exception.getFieldErrors()).containsKey("version"));
        assertThat(beneficiario.getMatricula()).isEqualTo("ABC-123");
    }

    @Test
    void updateCanKeepItsOwnEnrollment() {
        prepareUpdate(TENANT_A);
        Beneficiario beneficiario = currentBeneficiario();
        when(beneficiarioRepository.saveAndFlush(any(Beneficiario.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        BeneficiarioResult result = beneficiarioService.update(
                BENEFICIARIO_ID, validUpdateCommand(VERSION));

        verify(beneficiarioRepository).existsByTenantIdAndMatriculaAndIdNot(
                TENANT_A, "ABC-123", BENEFICIARIO_ID);
        assertThat(result.matricula()).isEqualTo("ABC-123");
        assertThat(beneficiario.getTenantId()).isEqualTo(TENANT_A);
    }

    @Test
    void duplicateEnrollmentOnUpdateDoesNotMutateOriginal() {
        selectTenant(TENANT_A);
        Beneficiario beneficiario = persistedBeneficiario(TENANT_A);
        when(beneficiarioRepository.findByIdAndTenantId(BENEFICIARIO_ID, TENANT_A))
                .thenReturn(Optional.of(beneficiario));
        when(pessoaRepository.findById(OTHER_PESSOA_ID))
                .thenReturn(Optional.of(pessoa(OTHER_PESSOA_ID, "Maria", "10000000280")));
        when(beneficiarioRepository.existsByTenantIdAndMatriculaAndIdNot(
                TENANT_A, "DUP-1", BENEFICIARIO_ID)).thenReturn(true);

        assertThatThrownBy(() -> beneficiarioService.update(
                BENEFICIARIO_ID,
                new BeneficiarioUpdateCommand(
                        OTHER_PESSOA_ID,
                        "dup-1",
                        TipoBeneficiario.DEPENDENTE,
                        StatusBeneficiario.INATIVO,
                        null,
                        VERSION)))
                .isInstanceOf(MatriculaAlreadyExistsException.class);
        assertThat(beneficiario.getMatricula()).isEqualTo("ABC-123");
        assertThat(beneficiario.getPessoa().getId()).isEqualTo(PESSOA_ID);
        verify(beneficiarioRepository, never()).saveAndFlush(any());
    }

    @Test
    void crossTenantUpdateLooksNotFoundAndDoesNotMutateOriginal() {
        selectTenant(TENANT_B);
        Beneficiario original = persistedBeneficiario(TENANT_A);
        when(beneficiarioRepository.findByIdAndTenantId(BENEFICIARIO_ID, TENANT_B))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> beneficiarioService.update(
                BENEFICIARIO_ID, validUpdateCommand(VERSION)))
                .isInstanceOf(BeneficiarioNotFoundException.class);

        assertThat(original.getMatricula()).isEqualTo("ABC-123");
        assertThat(original.getTenantId()).isEqualTo(TENANT_A);
        verifyNoInteractions(pessoaRepository);
        verify(beneficiarioRepository, never()).saveAndFlush(any());
    }

    @Test
    void translatesBroadOptimisticFailureOnUpdate() {
        prepareUpdate(TENANT_A);
        when(beneficiarioRepository.saveAndFlush(any(Beneficiario.class)))
                .thenThrow(new OptimisticLockingFailureException("stale"));

        assertThatThrownBy(() -> beneficiarioService.update(
                BENEFICIARIO_ID, validUpdateCommand(VERSION)))
                .isInstanceOf(StaleResourceException.class);
    }

    @Test
    void translatesUniqueAndPessoaForeignKeyRacesOnUpdate() {
        prepareUpdate(TENANT_A);
        when(beneficiarioRepository.saveAndFlush(any(Beneficiario.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "UK_BENEFICIARIO_TENANT_MATRICULA"));

        assertThatThrownBy(() -> beneficiarioService.update(
                BENEFICIARIO_ID, validUpdateCommand(VERSION)))
                .isInstanceOf(MatriculaAlreadyExistsException.class);

        Beneficiario second = persistedBeneficiario(TENANT_A);
        when(beneficiarioRepository.findByIdAndTenantId(BENEFICIARIO_ID, TENANT_A))
                .thenReturn(Optional.of(second));
        when(beneficiarioRepository.saveAndFlush(any(Beneficiario.class)))
                .thenThrow(new DataIntegrityViolationException("FK_BENEFICIARIO_PESSOA"));

        assertThatThrownBy(() -> beneficiarioService.update(
                BENEFICIARIO_ID, validUpdateCommand(VERSION)))
                .isInstanceOf(PessoaNotFoundException.class);
    }

    @Test
    void deleteIsTenantScopedAndFlushesInsideService() {
        selectTenant(TENANT_A);
        Beneficiario beneficiario = persistedBeneficiario(TENANT_A);
        when(beneficiarioRepository.findByIdAndTenantId(BENEFICIARIO_ID, TENANT_A))
                .thenReturn(Optional.of(beneficiario));

        beneficiarioService.delete(BENEFICIARIO_ID);

        verify(beneficiarioRepository).findByIdAndTenantId(BENEFICIARIO_ID, TENANT_A);
        verify(beneficiarioRepository).delete(beneficiario);
        verify(beneficiarioRepository).flush();
    }

    @Test
    void crossTenantDeleteLooksNotFoundAndDoesNotDeleteAnything() {
        selectTenant(TENANT_B);
        when(beneficiarioRepository.findByIdAndTenantId(BENEFICIARIO_ID, TENANT_B))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> beneficiarioService.delete(BENEFICIARIO_ID))
                .isInstanceOf(BeneficiarioNotFoundException.class);
        verify(beneficiarioRepository, never()).delete(any());
        verify(beneficiarioRepository, never()).flush();
    }

    @Test
    void translatesBroadOptimisticFailureRaisedByDeleteFlush() {
        selectTenant(TENANT_A);
        Beneficiario beneficiario = persistedBeneficiario(TENANT_A);
        when(beneficiarioRepository.findByIdAndTenantId(BENEFICIARIO_ID, TENANT_A))
                .thenReturn(Optional.of(beneficiario));
        doThrow(new OptimisticLockingFailureException("stale"))
                .when(beneficiarioRepository).flush();

        assertThatThrownBy(() -> beneficiarioService.delete(BENEFICIARIO_ID))
                .isInstanceOf(StaleResourceException.class);
    }

    private void preparePessoaForWrite(Long pessoaId) {
        selectTenant(TENANT_A);
        when(pessoaRepository.findById(pessoaId))
                .thenReturn(Optional.of(pessoa(pessoaId, "João", "10000000108")));
    }

    private void prepareUpdate(String tenantId) {
        selectTenant(tenantId);
        Beneficiario beneficiario = persistedBeneficiario(tenantId);
        when(beneficiarioRepository.findByIdAndTenantId(BENEFICIARIO_ID, tenantId))
                .thenReturn(Optional.of(beneficiario));
        when(pessoaRepository.findById(PESSOA_ID)).thenReturn(Optional.of(beneficiario.getPessoa()));
    }

    private Beneficiario currentBeneficiario() {
        return beneficiarioRepository.findByIdAndTenantId(BENEFICIARIO_ID, TENANT_A)
                .orElseThrow();
    }

    private static BeneficiarioCreateCommand validCreateCommand() {
        return new BeneficiarioCreateCommand(
                PESSOA_ID,
                "ABC-123",
                TipoBeneficiario.TITULAR,
                StatusBeneficiario.ATIVO,
                LocalDate.of(2026, 1, 10));
    }

    private static BeneficiarioUpdateCommand validUpdateCommand(Long version) {
        return new BeneficiarioUpdateCommand(
                PESSOA_ID,
                "ABC-123",
                TipoBeneficiario.TITULAR,
                StatusBeneficiario.ATIVO,
                LocalDate.of(2026, 1, 10),
                version);
    }

    private static BeneficiarioSearchCriteria defaultSearch() {
        return new BeneficiarioSearchCriteria(0, 20, null, null, null, null);
    }

    private static Pessoa pessoa(Long id, String nome, String cpf) {
        Pessoa pessoa = new Pessoa(nome, cpf, LocalDate.of(1990, 1, 1), null);
        ReflectionTestUtils.setField(pessoa, "id", id);
        ReflectionTestUtils.setField(pessoa, "version", 0L);
        ReflectionTestUtils.setField(pessoa, "createdAt", TIMESTAMP);
        ReflectionTestUtils.setField(pessoa, "updatedAt", TIMESTAMP);
        return pessoa;
    }

    private static Beneficiario persistedBeneficiario(String tenantId) {
        Beneficiario beneficiario = new Beneficiario(
                pessoa(PESSOA_ID, "João da Silva", "10000000108"),
                tenantId,
                "ABC-123",
                TipoBeneficiario.TITULAR,
                StatusBeneficiario.ATIVO,
                LocalDate.of(2026, 1, 10));
        setPersistenceFields(beneficiario, BENEFICIARIO_ID, VERSION);
        return beneficiario;
    }

    private static void setPersistenceFields(
            Beneficiario beneficiario,
            Long id,
            Long version
    ) {
        ReflectionTestUtils.setField(beneficiario, "id", id);
        ReflectionTestUtils.setField(beneficiario, "version", version);
        ReflectionTestUtils.setField(beneficiario, "createdAt", TIMESTAMP);
        ReflectionTestUtils.setField(beneficiario, "updatedAt", TIMESTAMP);
    }

    private static void selectTenant(String tenantId) {
        TenantContext.setTenantId(tenantId);
    }
}
