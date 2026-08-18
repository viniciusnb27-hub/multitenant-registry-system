package br.com.desafio.multitenant.beneficiario.application;

import br.com.desafio.multitenant.beneficiario.domain.Beneficiario;
import br.com.desafio.multitenant.beneficiario.domain.InvalidMatriculaException;
import br.com.desafio.multitenant.beneficiario.domain.Matricula;
import br.com.desafio.multitenant.beneficiario.domain.StatusBeneficiario;
import br.com.desafio.multitenant.beneficiario.domain.TipoBeneficiario;
import br.com.desafio.multitenant.beneficiario.infrastructure.BeneficiarioRepository;
import br.com.desafio.multitenant.pessoa.application.PessoaNotFoundException;
import br.com.desafio.multitenant.pessoa.application.StaleResourceException;
import br.com.desafio.multitenant.pessoa.domain.Pessoa;
import br.com.desafio.multitenant.pessoa.infrastructure.PessoaRepository;
import br.com.desafio.multitenant.tenant.infrastructure.TenantContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@Service
public class BeneficiarioService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final String MATRICULA_UNIQUE_CONSTRAINT =
            "UK_BENEFICIARIO_TENANT_MATRICULA";
    private static final String PESSOA_FOREIGN_KEY = "FK_BENEFICIARIO_PESSOA";
    private static final Map<String, String> SORT_PROPERTIES = Map.of(
            "nome", "pessoa.nome",
            "matricula", "matricula",
            "status", "status",
            "dataadesao", "dataAdesao",
            "createdat", "createdAt"
    );

    private final BeneficiarioRepository beneficiarioRepository;
    private final PessoaRepository pessoaRepository;

    public BeneficiarioService(
            BeneficiarioRepository beneficiarioRepository,
            PessoaRepository pessoaRepository
    ) {
        this.beneficiarioRepository = beneficiarioRepository;
        this.pessoaRepository = pessoaRepository;
    }

    @PreAuthorize("hasRole('TENANT_OPERATOR')")
    @Transactional
    public BeneficiarioResult create(BeneficiarioCreateCommand command) {
        String tenantId = TenantContext.getRequiredTenantId();
        NormalizedBeneficiarioData data = normalizeAndValidate(command);
        Pessoa pessoa = findPessoa(data.pessoaId());

        if (beneficiarioRepository.existsByTenantIdAndMatricula(
                tenantId, data.matricula())) {
            throw new MatriculaAlreadyExistsException();
        }

        Beneficiario beneficiario = new Beneficiario(
                pessoa,
                tenantId,
                data.matricula(),
                data.tipo(),
                data.status(),
                data.dataAdesao()
        );
        try {
            return toResult(beneficiarioRepository.saveAndFlush(beneficiario));
        } catch (DataIntegrityViolationException exception) {
            throw translateIntegrityViolation(exception, data.pessoaId());
        }
    }

    @PreAuthorize("hasRole('TENANT_OPERATOR')")
    @Transactional(readOnly = true)
    public Page<BeneficiarioResult> findAll(BeneficiarioSearchCriteria criteria) {
        String tenantId = TenantContext.getRequiredTenantId();
        ValidatedSearch search = validateSearch(criteria);
        return beneficiarioRepository.findAllByTenantWithFilters(
                        tenantId,
                        search.nome(),
                        search.status(),
                        search.matricula(),
                        search.pageable())
                .map(BeneficiarioService::toResult);
    }

    @PreAuthorize("hasRole('TENANT_OPERATOR')")
    @Transactional(readOnly = true)
    public BeneficiarioResult findById(Long id) {
        String tenantId = TenantContext.getRequiredTenantId();
        return toResult(findBeneficiario(id, tenantId));
    }

    @PreAuthorize("hasRole('TENANT_OPERATOR')")
    @Transactional
    public BeneficiarioResult update(Long id, BeneficiarioUpdateCommand command) {
        String tenantId = TenantContext.getRequiredTenantId();
        Beneficiario beneficiario = findBeneficiario(id, tenantId);
        validateVersion(command, beneficiario);
        NormalizedBeneficiarioData data = normalizeAndValidate(command);
        Pessoa pessoa = findPessoa(data.pessoaId());

        if (beneficiarioRepository.existsByTenantIdAndMatriculaAndIdNot(
                tenantId, data.matricula(), beneficiario.getId())) {
            throw new MatriculaAlreadyExistsException();
        }

        beneficiario.update(
                pessoa,
                data.matricula(),
                data.tipo(),
                data.status(),
                data.dataAdesao()
        );
        try {
            return toResult(beneficiarioRepository.saveAndFlush(beneficiario));
        } catch (OptimisticLockingFailureException exception) {
            throw new StaleResourceException();
        } catch (DataIntegrityViolationException exception) {
            throw translateIntegrityViolation(exception, data.pessoaId());
        }
    }

    @PreAuthorize("hasRole('TENANT_OPERATOR')")
    @Transactional
    public void delete(Long id) {
        String tenantId = TenantContext.getRequiredTenantId();
        Beneficiario beneficiario = findBeneficiario(id, tenantId);

        try {
            beneficiarioRepository.delete(beneficiario);
            beneficiarioRepository.flush();
        } catch (OptimisticLockingFailureException exception) {
            throw new StaleResourceException();
        }
    }

    private Beneficiario findBeneficiario(Long id, String tenantId) {
        if (id == null || id <= 0) {
            throw new BeneficiarioNotFoundException(id);
        }
        return beneficiarioRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new BeneficiarioNotFoundException(id));
    }

    private Pessoa findPessoa(Long pessoaId) {
        return pessoaRepository.findById(pessoaId)
                .orElseThrow(() -> new PessoaNotFoundException(pessoaId));
    }

    private static void validateVersion(
            BeneficiarioUpdateCommand command,
            Beneficiario beneficiario
    ) {
        if (command == null) {
            throw invalidCommand();
        }
        if (command.version() == null || command.version() < 0) {
            throw new InvalidBeneficiarioDataException(
                    Map.of("version", "Versão é obrigatória e não pode ser negativa"));
        }
        if (!Objects.equals(command.version(), beneficiario.getVersion())) {
            throw new StaleResourceException();
        }
    }

    private static NormalizedBeneficiarioData normalizeAndValidate(
            BeneficiarioCreateCommand command
    ) {
        if (command == null) {
            throw invalidCommand();
        }
        return normalizeAndValidate(
                command.pessoaId(),
                command.matricula(),
                command.tipo(),
                command.status(),
                command.dataAdesao());
    }

    private static NormalizedBeneficiarioData normalizeAndValidate(
            BeneficiarioUpdateCommand command
    ) {
        if (command == null) {
            throw invalidCommand();
        }
        return normalizeAndValidate(
                command.pessoaId(),
                command.matricula(),
                command.tipo(),
                command.status(),
                command.dataAdesao());
    }

    private static NormalizedBeneficiarioData normalizeAndValidate(
            Long pessoaId,
            String rawMatricula,
            TipoBeneficiario tipo,
            StatusBeneficiario status,
            LocalDate dataAdesao
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();

        if (pessoaId == null || pessoaId <= 0) {
            fieldErrors.put("pessoaId", "Pessoa deve possuir um ID positivo");
        }

        String matricula = null;
        try {
            matricula = Matricula.parse(rawMatricula).value();
        } catch (InvalidMatriculaException exception) {
            fieldErrors.put("matricula", exception.getMessage());
        }

        if (tipo == null) {
            fieldErrors.put("tipo", "Tipo é obrigatório");
        }
        if (status == null) {
            fieldErrors.put("status", "Status é obrigatório");
        }
        if (dataAdesao != null && dataAdesao.isAfter(LocalDate.now())) {
            fieldErrors.put("dataAdesao", "Data de adesão não pode estar no futuro");
        }

        if (!fieldErrors.isEmpty()) {
            throw new InvalidBeneficiarioDataException(fieldErrors);
        }
        return new NormalizedBeneficiarioData(
                pessoaId, matricula, tipo, status, dataAdesao);
    }

    private static ValidatedSearch validateSearch(BeneficiarioSearchCriteria criteria) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        if (criteria == null) {
            throw new InvalidBeneficiarioDataException(
                    Map.of("page", "Critérios de busca são obrigatórios"));
        }

        if (criteria.page() < 0) {
            fieldErrors.put("page", "Página não pode ser negativa");
        }
        if (criteria.size() < 1 || criteria.size() > MAX_PAGE_SIZE) {
            fieldErrors.put("size", "Tamanho da página deve estar entre 1 e 100");
        }

        String nome = normalizeOptional(criteria.nome());
        if (nome != null && nome.length() > 150) {
            fieldErrors.put("nome", "Filtro de nome deve possuir no máximo 150 caracteres");
        }

        String matricula = null;
        try {
            matricula = Matricula.normalizeSearchTerm(criteria.matricula());
        } catch (InvalidMatriculaException exception) {
            fieldErrors.put("matricula", exception.getMessage());
        }

        Sort sort = parseSort(criteria.sort(), fieldErrors);
        if (!fieldErrors.isEmpty()) {
            throw new InvalidBeneficiarioDataException(fieldErrors);
        }

        Pageable pageable = PageRequest.of(criteria.page(), criteria.size(), sort);
        return new ValidatedSearch(
                nome, criteria.status(), matricula, pageable);
    }

    private static Sort parseSort(String rawSort, Map<String, String> fieldErrors) {
        String candidate = rawSort == null || rawSort.isBlank()
                ? "nome,asc"
                : rawSort.trim();
        String[] parts = candidate.split(",", -1);
        if (parts.length > 2 || parts[0].isBlank()) {
            fieldErrors.put("sort", "Ordenação inválida");
            return Sort.unsorted();
        }

        String property = SORT_PROPERTIES.get(parts[0].trim().toLowerCase(Locale.ROOT));
        Sort.Direction direction = Sort.Direction.ASC;
        if (parts.length == 2) {
            try {
                direction = Sort.Direction.fromString(parts[1].trim());
            } catch (IllegalArgumentException exception) {
                fieldErrors.put("sort", "Direção deve ser asc ou desc");
            }
        }
        if (property == null) {
            fieldErrors.put(
                    "sort",
                    "Ordene apenas por nome, matricula, status, dataAdesao ou createdAt");
        }
        if (property == null || fieldErrors.containsKey("sort")) {
            return Sort.unsorted();
        }

        return Sort.by(direction, property).and(Sort.by(Sort.Direction.ASC, "id"));
    }

    private static String normalizeOptional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static RuntimeException translateIntegrityViolation(
            DataIntegrityViolationException exception,
            Long pessoaId
    ) {
        if (isConstraintViolation(exception, MATRICULA_UNIQUE_CONSTRAINT)) {
            return new MatriculaAlreadyExistsException();
        }
        if (isConstraintViolation(exception, PESSOA_FOREIGN_KEY)) {
            return new PessoaNotFoundException(pessoaId);
        }
        return exception;
    }

    private static boolean isConstraintViolation(Throwable failure, String expectedConstraint) {
        String expected = expectedConstraint.toUpperCase(Locale.ROOT);
        Throwable current = failure;
        while (current != null) {
            if (current instanceof org.hibernate.exception.ConstraintViolationException violation) {
                String constraintName = violation.getConstraintName();
                if (constraintName != null
                        && constraintName.toUpperCase(Locale.ROOT).endsWith(expected)) {
                    return true;
                }
            }
            String message = current.getMessage();
            if (message != null && message.toUpperCase(Locale.ROOT).contains(expected)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private static BeneficiarioResult toResult(Beneficiario beneficiario) {
        Pessoa pessoa = beneficiario.getPessoa();
        return new BeneficiarioResult(
                beneficiario.getId(),
                new BeneficiarioPessoaResult(
                        pessoa.getId(), pessoa.getNome(), pessoa.getCpf()),
                beneficiario.getMatricula(),
                beneficiario.getTipo(),
                beneficiario.getStatus(),
                beneficiario.getDataAdesao(),
                beneficiario.getVersion(),
                beneficiario.getCreatedAt(),
                beneficiario.getUpdatedAt()
        );
    }

    private static InvalidBeneficiarioDataException invalidCommand() {
        return new InvalidBeneficiarioDataException(
                Map.of("request", "Dados do Beneficiário são obrigatórios"));
    }

    private record NormalizedBeneficiarioData(
            Long pessoaId,
            String matricula,
            TipoBeneficiario tipo,
            StatusBeneficiario status,
            LocalDate dataAdesao
    ) {
    }

    private record ValidatedSearch(
            String nome,
            StatusBeneficiario status,
            String matricula,
            Pageable pageable
    ) {
    }
}
