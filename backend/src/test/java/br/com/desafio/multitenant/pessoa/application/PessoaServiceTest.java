package br.com.desafio.multitenant.pessoa.application;

import br.com.desafio.multitenant.beneficiario.infrastructure.BeneficiarioRepository;
import br.com.desafio.multitenant.pessoa.domain.Pessoa;
import br.com.desafio.multitenant.pessoa.infrastructure.PessoaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PessoaServiceTest {

    private static final Long PERSON_ID = 7L;
    private static final Long VERSION = 3L;

    @Mock
    private PessoaRepository pessoaRepository;

    @Mock
    private BeneficiarioRepository beneficiarioRepository;

    private PessoaService pessoaService;

    @BeforeEach
    void setUp() {
        pessoaService = new PessoaService(pessoaRepository, beneficiarioRepository);
    }

    @Test
    void createsPessoaWithNormalizedValues() {
        when(pessoaRepository.existsByCpf("52998224725")).thenReturn(false);
        when(pessoaRepository.saveAndFlush(any(Pessoa.class))).thenAnswer(invocation -> {
            Pessoa pessoa = invocation.getArgument(0);
            setPersistenceFields(pessoa, PERSON_ID, 0L);
            return pessoa;
        });

        PessoaResult result = pessoaService.create(new PessoaCreateCommand(
                "  Maria Silva  ",
                " 529.982.247-25 ",
                LocalDate.of(1990, 5, 10),
                " maria@example.com "));

        ArgumentCaptor<Pessoa> captor = ArgumentCaptor.forClass(Pessoa.class);
        verify(pessoaRepository).saveAndFlush(captor.capture());
        Pessoa saved = captor.getValue();
        assertThat(saved.getNome()).isEqualTo("Maria Silva");
        assertThat(saved.getCpf()).isEqualTo("52998224725");
        assertThat(saved.getEmail()).isEqualTo("maria@example.com");
        assertThat(result.id()).isEqualTo(PERSON_ID);
        assertThat(result.cpf()).isEqualTo("52998224725");
    }

    @Test
    void convertsBlankOptionalEmailToNull() {
        when(pessoaRepository.saveAndFlush(any(Pessoa.class))).thenAnswer(invocation -> {
            Pessoa pessoa = invocation.getArgument(0);
            setPersistenceFields(pessoa, PERSON_ID, 0L);
            return pessoa;
        });

        PessoaResult result = pessoaService.create(new PessoaCreateCommand(
                "Maria Silva", "52998224725", null, "   "));

        assertThat(result.email()).isNull();
    }

    @Test
    void rejectsAllInvalidCreationFieldsBeforeRepositoryAccess() {
        PessoaCreateCommand command = new PessoaCreateCommand(
                " x ", "111.111.111-11", LocalDate.now().plusDays(1), "invalid-email");

        assertThatThrownBy(() -> pessoaService.create(command))
                .isInstanceOfSatisfying(InvalidPessoaDataException.class, exception ->
                        assertThat(exception.getFieldErrors())
                                .containsKeys("nome", "cpf", "dataNascimento", "email"));
        verifyNoInteractions(pessoaRepository, beneficiarioRepository);
    }

    @Test
    void rejectsNameLongerThanDatabaseColumn() {
        PessoaCreateCommand command = new PessoaCreateCommand(
                "a".repeat(151), "52998224725", null, null);

        assertThatThrownBy(() -> pessoaService.create(command))
                .isInstanceOfSatisfying(InvalidPessoaDataException.class, exception ->
                        assertThat(exception.getFieldErrors()).containsKey("nome"));
    }

    @Test
    void rejectsEmailLongerThanDatabaseColumn() {
        String email = "a".repeat(245) + "@example.com";

        assertThatThrownBy(() -> pessoaService.create(new PessoaCreateCommand(
                "Maria Silva", "52998224725", null, email)))
                .isInstanceOfSatisfying(InvalidPessoaDataException.class, exception ->
                        assertThat(exception.getFieldErrors()).containsKey("email"));
    }

    @Test
    void rejectsStructurallyInvalidEmailAddresses() {
        List<String> invalidEmails = List.of(
                ".maria@example.com",
                "maria..silva@example.com",
                "maria@example..com",
                "maria@-example.com"
        );

        invalidEmails.forEach(email -> assertThatThrownBy(() -> pessoaService.create(
                new PessoaCreateCommand("Maria Silva", "52998224725", null, email)))
                .isInstanceOfSatisfying(InvalidPessoaDataException.class, exception ->
                        assertThat(exception.getFieldErrors()).containsKey("email")));
        verifyNoInteractions(pessoaRepository, beneficiarioRepository);
    }

    @Test
    void rejectsCpfAlreadyKnownBeforeSaving() {
        when(pessoaRepository.existsByCpf("52998224725")).thenReturn(true);

        assertThatThrownBy(() -> pessoaService.create(validCreateCommand()))
                .isInstanceOf(CpfAlreadyExistsException.class);
        verify(pessoaRepository, never()).saveAndFlush(any());
    }

    @Test
    void translatesCpfConstraintRaceOnCreate() {
        when(pessoaRepository.saveAndFlush(any(Pessoa.class)))
                .thenThrow(new DataIntegrityViolationException("UK_PESSOA_CPF"));

        assertThatThrownBy(() -> pessoaService.create(validCreateCommand()))
                .isInstanceOf(CpfAlreadyExistsException.class);
    }

    @Test
    void doesNotMislabelUnknownIntegrityFailureAsDuplicateCpf() {
        DataIntegrityViolationException failure =
                new DataIntegrityViolationException("CK_PESSOA_NOME");
        when(pessoaRepository.saveAndFlush(any(Pessoa.class))).thenThrow(failure);

        assertThatThrownBy(() -> pessoaService.create(validCreateCommand()))
                .isSameAs(failure);
    }

    @Test
    void findsPessoaByIdAndMapsAllFields() {
        Pessoa pessoa = persistedPessoa();
        when(pessoaRepository.findById(PERSON_ID)).thenReturn(Optional.of(pessoa));

        PessoaResult result = pessoaService.findById(PERSON_ID);

        assertThat(result)
                .extracting(
                        PessoaResult::id,
                        PessoaResult::nome,
                        PessoaResult::cpf,
                        PessoaResult::version)
                .containsExactly(PERSON_ID, "Maria Silva", "52998224725", VERSION);
        assertThat(result.createdAt()).isNotNull();
        assertThat(result.updatedAt()).isNotNull();
    }

    @Test
    void reportsPessoaNotFoundWithoutGenericFindAll() {
        when(pessoaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> pessoaService.findById(99L))
                .isInstanceOf(PessoaNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void listsWithNormalizedFiltersPaginationAndDeterministicSort() {
        Pessoa pessoa = persistedPessoa();
        when(pessoaRepository.findAllWithFilters(any(), any(), any()))
                .thenAnswer(invocation -> new PageImpl<>(
                        List.of(pessoa), invocation.getArgument(2), 1));

        Page<PessoaResult> result = pessoaService.findAll(new PessoaSearchCriteria(
                2, 25, "  maria  ", " 529.982 ", "createdAt,desc"));

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(pessoaRepository).findAllWithFilters(
                org.mockito.ArgumentMatchers.eq("maria"),
                org.mockito.ArgumentMatchers.eq("529982"),
                pageableCaptor.capture());
        Pageable pageable = pageableCaptor.getValue();
        assertThat(pageable.getPageNumber()).isEqualTo(2);
        assertThat(pageable.getPageSize()).isEqualTo(25);
        assertThat(pageable.getSort().getOrderFor("createdAt").getDirection())
                .isEqualTo(Sort.Direction.DESC);
        assertThat(pageable.getSort().getOrderFor("id").getDirection())
                .isEqualTo(Sort.Direction.ASC);
        assertThat(result.getContent()).hasSize(1);
    }

    @Test
    void ignoresBlankSearchFiltersAndUsesDefaultSort() {
        when(pessoaRepository.findAllWithFilters(any(), any(), any()))
                .thenReturn(Page.empty());

        pessoaService.findAll(new PessoaSearchCriteria(0, 20, "  ", "  ", null));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(pessoaRepository).findAllWithFilters(
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull(),
                captor.capture());
        assertThat(captor.getValue().getSort().getOrderFor("nome").getDirection())
                .isEqualTo(Sort.Direction.ASC);
        assertThat(captor.getValue().getSort().getOrderFor("id")).isNotNull();
    }

    @Test
    void rejectsInvalidPaginationAndSearchValuesTogether() {
        PessoaSearchCriteria criteria = new PessoaSearchCriteria(
                -1, 101, null, "123A", "id,sideways");

        assertThatThrownBy(() -> pessoaService.findAll(criteria))
                .isInstanceOfSatisfying(InvalidPessoaDataException.class, exception ->
                        assertThat(exception.getFieldErrors())
                                .containsKeys("page", "size", "cpf", "sort"));
        verifyNoInteractions(pessoaRepository);
    }

    @Test
    void rejectsZeroPageSize() {
        assertThatThrownBy(() -> pessoaService.findAll(
                new PessoaSearchCriteria(0, 0, null, null, "cpf")))
                .isInstanceOfSatisfying(InvalidPessoaDataException.class, exception ->
                        assertThat(exception.getFieldErrors()).containsKey("size"));
    }

    @Test
    void rejectsNegativePageSizeAndInvalidSortDirectionIndependently() {
        assertThatThrownBy(() -> pessoaService.findAll(
                new PessoaSearchCriteria(0, -1, null, null, "nome,asc")))
                .isInstanceOfSatisfying(InvalidPessoaDataException.class, exception ->
                        assertThat(exception.getFieldErrors()).containsOnlyKeys("size"));

        assertThatThrownBy(() -> pessoaService.findAll(
                new PessoaSearchCriteria(0, 20, null, null, "nome,sideways")))
                .isInstanceOfSatisfying(InvalidPessoaDataException.class, exception ->
                        assertThat(exception.getFieldErrors())
                                .containsEntry("sort", "Direção deve ser asc ou desc"));
        verifyNoInteractions(pessoaRepository);
    }

    @Test
    void updatesNormalizedFieldsWhenVersionMatches() {
        Pessoa pessoa = persistedPessoa();
        when(pessoaRepository.findById(PERSON_ID)).thenReturn(Optional.of(pessoa));
        when(pessoaRepository.saveAndFlush(pessoa)).thenAnswer(invocation -> {
            ReflectionTestUtils.setField(pessoa, "version", VERSION + 1);
            return pessoa;
        });

        PessoaResult result = pessoaService.update(PERSON_ID, new PessoaUpdateCommand(
                "  Maria Souza ", "123.456.789-09", LocalDate.of(1991, 1, 1),
                " maria.souza@example.com ", VERSION));

        assertThat(pessoa.getNome()).isEqualTo("Maria Souza");
        assertThat(pessoa.getCpf()).isEqualTo("12345678909");
        assertThat(result.email()).isEqualTo("maria.souza@example.com");
        assertThat(result.version()).isEqualTo(VERSION + 1);
        verify(pessoaRepository).existsByCpfAndIdNot("12345678909", PERSON_ID);
        verify(pessoaRepository).saveAndFlush(pessoa);
    }

    @Test
    void updatesWhileKeepingTheCpfOwnedByTheSamePessoa() {
        Pessoa pessoa = persistedPessoa();
        when(pessoaRepository.findById(PERSON_ID)).thenReturn(Optional.of(pessoa));
        when(pessoaRepository.existsByCpfAndIdNot("52998224725", PERSON_ID)).thenReturn(false);
        when(pessoaRepository.saveAndFlush(pessoa)).thenReturn(pessoa);

        PessoaResult result = pessoaService.update(PERSON_ID, new PessoaUpdateCommand(
                "Maria Atualizada", "529.982.247-25", null, null, VERSION));

        assertThat(result.cpf()).isEqualTo("52998224725");
        verify(pessoaRepository).existsByCpfAndIdNot("52998224725", PERSON_ID);
        verify(pessoaRepository).saveAndFlush(pessoa);
    }

    @Test
    void rejectsStaleVersionBeforeMutatingOrCheckingCpf() {
        Pessoa pessoa = persistedPessoa();
        when(pessoaRepository.findById(PERSON_ID)).thenReturn(Optional.of(pessoa));

        assertThatThrownBy(() -> pessoaService.update(PERSON_ID, new PessoaUpdateCommand(
                "Changed", "12345678909", null, null, VERSION - 1)))
                .isInstanceOf(StaleResourceException.class);
        assertThat(pessoa.getNome()).isEqualTo("Maria Silva");
        verify(pessoaRepository, never()).existsByCpfAndIdNot(any(), any());
        verify(pessoaRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsMissingAndNegativeUpdateVersionAsFieldError() {
        Pessoa pessoa = persistedPessoa();
        when(pessoaRepository.findById(PERSON_ID)).thenReturn(Optional.of(pessoa));

        assertThatThrownBy(() -> pessoaService.update(PERSON_ID, new PessoaUpdateCommand(
                "Maria", "52998224725", null, null, null)))
                .isInstanceOfSatisfying(InvalidPessoaDataException.class, exception ->
                        assertThat(exception.getFieldErrors()).containsKey("version"));

        assertThatThrownBy(() -> pessoaService.update(PERSON_ID, new PessoaUpdateCommand(
                "Maria", "52998224725", null, null, -1L)))
                .isInstanceOfSatisfying(InvalidPessoaDataException.class, exception ->
                        assertThat(exception.getFieldErrors()).containsKey("version"));
    }

    @Test
    void rejectsCpfOwnedByAnotherPessoaOnUpdate() {
        Pessoa pessoa = persistedPessoa();
        when(pessoaRepository.findById(PERSON_ID)).thenReturn(Optional.of(pessoa));
        when(pessoaRepository.existsByCpfAndIdNot("12345678909", PERSON_ID)).thenReturn(true);

        assertThatThrownBy(() -> pessoaService.update(PERSON_ID, new PessoaUpdateCommand(
                "Maria", "12345678909", null, null, VERSION)))
                .isInstanceOf(CpfAlreadyExistsException.class);
        verify(pessoaRepository, never()).saveAndFlush(any());
    }

    @Test
    void translatesEquivalentOptimisticLockFailureOnUpdate() {
        Pessoa pessoa = persistedPessoa();
        when(pessoaRepository.findById(PERSON_ID)).thenReturn(Optional.of(pessoa));
        when(pessoaRepository.saveAndFlush(pessoa))
                .thenThrow(new OptimisticLockingFailureException("optimistic race"));

        assertThatThrownBy(() -> pessoaService.update(PERSON_ID, new PessoaUpdateCommand(
                "Maria", "52998224725", null, null, VERSION)))
                .isInstanceOf(StaleResourceException.class);
    }

    @Test
    void translatesCpfConstraintRaceOnUpdate() {
        Pessoa pessoa = persistedPessoa();
        when(pessoaRepository.findById(PERSON_ID)).thenReturn(Optional.of(pessoa));
        when(pessoaRepository.saveAndFlush(pessoa))
                .thenThrow(new DataIntegrityViolationException("UK_PESSOA_CPF"));

        assertThatThrownBy(() -> pessoaService.update(PERSON_ID, new PessoaUpdateCommand(
                "Maria", "52998224725", null, null, VERSION)))
                .isInstanceOf(CpfAlreadyExistsException.class);
    }

    @Test
    void deletesUnreferencedPessoaAndFlushesConstraintChecks() {
        Pessoa pessoa = persistedPessoa();
        when(pessoaRepository.findById(PERSON_ID)).thenReturn(Optional.of(pessoa));
        when(beneficiarioRepository.existsByPessoaId(PERSON_ID)).thenReturn(false);

        pessoaService.delete(PERSON_ID);

        verify(pessoaRepository).delete(pessoa);
        verify(pessoaRepository).flush();
    }

    @Test
    void refusesToDeleteReferencedPessoa() {
        Pessoa pessoa = persistedPessoa();
        when(pessoaRepository.findById(PERSON_ID)).thenReturn(Optional.of(pessoa));
        when(beneficiarioRepository.existsByPessoaId(PERSON_ID)).thenReturn(true);

        assertThatThrownBy(() -> pessoaService.delete(PERSON_ID))
                .isInstanceOf(PessoaInUseException.class);
        verify(pessoaRepository, never()).delete(any());
        verify(pessoaRepository, never()).flush();
    }

    @Test
    void translatesForeignKeyRaceDetectedByFlushOnDelete() {
        Pessoa pessoa = persistedPessoa();
        when(pessoaRepository.findById(PERSON_ID)).thenReturn(Optional.of(pessoa));
        doThrow(new DataIntegrityViolationException("FK_BENEFICIARIO_PESSOA"))
                .when(pessoaRepository).flush();

        assertThatThrownBy(() -> pessoaService.delete(PERSON_ID))
                .isInstanceOf(PessoaInUseException.class);
    }

    @Test
    void translatesEquivalentOptimisticLockFailureOnDelete() {
        Pessoa pessoa = persistedPessoa();
        when(pessoaRepository.findById(PERSON_ID)).thenReturn(Optional.of(pessoa));
        doThrow(new OptimisticLockingFailureException("optimistic race"))
                .when(pessoaRepository).flush();

        assertThatThrownBy(() -> pessoaService.delete(PERSON_ID))
                .isInstanceOf(StaleResourceException.class);
    }

    private static PessoaCreateCommand validCreateCommand() {
        return new PessoaCreateCommand("Maria Silva", "52998224725", null, null);
    }

    private static Pessoa persistedPessoa() {
        Pessoa pessoa = new Pessoa(
                "Maria Silva", "52998224725", LocalDate.of(1990, 5, 10),
                "maria@example.com");
        setPersistenceFields(pessoa, PERSON_ID, VERSION);
        OffsetDateTime timestamp = OffsetDateTime.of(
                2026, 8, 18, 12, 0, 0, 0, ZoneOffset.UTC);
        ReflectionTestUtils.setField(pessoa, "createdAt", timestamp);
        ReflectionTestUtils.setField(pessoa, "updatedAt", timestamp);
        return pessoa;
    }

    private static void setPersistenceFields(Pessoa pessoa, Long id, Long version) {
        ReflectionTestUtils.setField(pessoa, "id", id);
        ReflectionTestUtils.setField(pessoa, "version", version);
    }
}
