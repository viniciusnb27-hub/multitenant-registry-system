package br.com.desafio.multitenant.pessoa.application;

import br.com.desafio.multitenant.beneficiario.infrastructure.BeneficiarioRepository;
import br.com.desafio.multitenant.pessoa.domain.Cpf;
import br.com.desafio.multitenant.pessoa.domain.InvalidCpfException;
import br.com.desafio.multitenant.pessoa.domain.Pessoa;
import br.com.desafio.multitenant.pessoa.infrastructure.PessoaRepository;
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
import java.util.regex.Pattern;

@Service
public class PessoaService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final String CPF_UNIQUE_CONSTRAINT = "UK_PESSOA_CPF";
    private static final String BENEFICIARIO_PESSOA_FK = "FK_BENEFICIARIO_PESSOA";
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile(
                    "^[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+"
                            + "(?:\\.[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+)*@"
                            + "(?:[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?\\.)+"
                            + "[A-Za-z]{2,63}$"
            );
    private static final Map<String, String> SORT_PROPERTIES = Map.of(
            "nome", "nome",
            "cpf", "cpf",
            "createdat", "createdAt"
    );

    private final PessoaRepository pessoaRepository;
    private final BeneficiarioRepository beneficiarioRepository;

    public PessoaService(
            PessoaRepository pessoaRepository,
            BeneficiarioRepository beneficiarioRepository
    ) {
        this.pessoaRepository = pessoaRepository;
        this.beneficiarioRepository = beneficiarioRepository;
    }

    @PreAuthorize("hasRole('GLOBAL_ADMIN')")
    @Transactional
    public PessoaResult create(PessoaCreateCommand command) {
        if (command == null) {
            throw invalidCommand();
        }

        NormalizedPessoaData data = normalizeAndValidate(
                command.nome(), command.cpf(), command.dataNascimento(), command.email());
        if (pessoaRepository.existsByCpf(data.cpf())) {
            throw new CpfAlreadyExistsException();
        }

        Pessoa pessoa = new Pessoa(
                data.nome(), data.cpf(), data.dataNascimento(), data.email());
        try {
            return toResult(pessoaRepository.saveAndFlush(pessoa));
        } catch (DataIntegrityViolationException exception) {
            if (isConstraintViolation(exception, CPF_UNIQUE_CONSTRAINT)) {
                throw new CpfAlreadyExistsException();
            }
            throw exception;
        }
    }

    @PreAuthorize("isAuthenticated()")
    @Transactional(readOnly = true)
    public Page<PessoaResult> findAll(PessoaSearchCriteria criteria) {
        ValidatedSearch search = validateSearch(criteria);
        return pessoaRepository.findAllWithFilters(
                        search.nome(), search.cpf(), search.pageable())
                .map(PessoaService::toResult);
    }

    @PreAuthorize("isAuthenticated()")
    @Transactional(readOnly = true)
    public PessoaResult findById(Long id) {
        return toResult(findPessoa(id));
    }

    @PreAuthorize("hasRole('GLOBAL_ADMIN')")
    @Transactional
    public PessoaResult update(Long id, PessoaUpdateCommand command) {
        Pessoa pessoa = findPessoa(id);
        validateVersion(command, pessoa);

        NormalizedPessoaData data = normalizeAndValidate(
                command.nome(), command.cpf(), command.dataNascimento(), command.email());
        if (pessoaRepository.existsByCpfAndIdNot(data.cpf(), pessoa.getId())) {
            throw new CpfAlreadyExistsException();
        }

        pessoa.update(data.nome(), data.cpf(), data.dataNascimento(), data.email());
        try {
            return toResult(pessoaRepository.saveAndFlush(pessoa));
        } catch (OptimisticLockingFailureException exception) {
            throw new StaleResourceException();
        } catch (DataIntegrityViolationException exception) {
            if (isConstraintViolation(exception, CPF_UNIQUE_CONSTRAINT)) {
                throw new CpfAlreadyExistsException();
            }
            throw exception;
        }
    }

    @PreAuthorize("hasRole('GLOBAL_ADMIN')")
    @Transactional
    public void delete(Long id) {
        Pessoa pessoa = findPessoa(id);
        if (beneficiarioRepository.existsByPessoaId(pessoa.getId())) {
            throw new PessoaInUseException(pessoa.getId());
        }

        try {
            pessoaRepository.delete(pessoa);
            pessoaRepository.flush();
        } catch (OptimisticLockingFailureException exception) {
            throw new StaleResourceException();
        } catch (DataIntegrityViolationException exception) {
            if (isConstraintViolation(exception, BENEFICIARIO_PESSOA_FK)) {
                throw new PessoaInUseException(pessoa.getId());
            }
            throw exception;
        }
    }

    private Pessoa findPessoa(Long id) {
        if (id == null || id <= 0) {
            throw new PessoaNotFoundException(id);
        }
        return pessoaRepository.findById(id)
                .orElseThrow(() -> new PessoaNotFoundException(id));
    }

    private static void validateVersion(PessoaUpdateCommand command, Pessoa pessoa) {
        if (command == null) {
            throw invalidCommand();
        }
        if (command.version() == null || command.version() < 0) {
            throw new InvalidPessoaDataException(
                    Map.of("version", "Versão é obrigatória e não pode ser negativa"));
        }
        if (!Objects.equals(command.version(), pessoa.getVersion())) {
            throw new StaleResourceException();
        }
    }

    private static NormalizedPessoaData normalizeAndValidate(
            String rawNome,
            String rawCpf,
            LocalDate dataNascimento,
            String rawEmail
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();

        String nome = rawNome == null ? null : rawNome.trim();
        if (nome == null || nome.length() < 2 || nome.length() > 150) {
            fieldErrors.put("nome", "Nome deve ter entre 2 e 150 caracteres");
        }

        String cpf = null;
        try {
            cpf = Cpf.parse(rawCpf).value();
        } catch (InvalidCpfException exception) {
            fieldErrors.put("cpf", exception.getMessage());
        }

        if (dataNascimento != null && dataNascimento.isAfter(LocalDate.now())) {
            fieldErrors.put("dataNascimento", "Data de nascimento não pode estar no futuro");
        }

        String email = rawEmail == null ? null : rawEmail.trim();
        if (email != null && email.isEmpty()) {
            email = null;
        }
        if (email != null
                && (email.length() > 254 || !EMAIL_PATTERN.matcher(email).matches())) {
            fieldErrors.put("email", "E-mail inválido");
        }

        if (!fieldErrors.isEmpty()) {
            throw new InvalidPessoaDataException(fieldErrors);
        }
        return new NormalizedPessoaData(nome, cpf, dataNascimento, email);
    }

    private static ValidatedSearch validateSearch(PessoaSearchCriteria criteria) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        if (criteria == null) {
            fieldErrors.put("page", "Critérios de busca são obrigatórios");
            throw new InvalidPessoaDataException(fieldErrors);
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

        String cpf = null;
        try {
            cpf = Cpf.normalizeSearchTerm(criteria.cpf());
        } catch (InvalidCpfException exception) {
            fieldErrors.put("cpf", exception.getMessage());
        }

        Sort sort = parseSort(criteria.sort(), fieldErrors);
        if (!fieldErrors.isEmpty()) {
            throw new InvalidPessoaDataException(fieldErrors);
        }

        Pageable pageable = PageRequest.of(criteria.page(), criteria.size(), sort);
        return new ValidatedSearch(nome, cpf, pageable);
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
            fieldErrors.put("sort", "Ordene apenas por nome, cpf ou createdAt");
        }
        if (property == null || fieldErrors.containsKey("sort")) {
            return Sort.unsorted();
        }

        return Sort.by(direction, property).and(Sort.by(Sort.Direction.ASC, "id"));
    }

    private static String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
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

    private static PessoaResult toResult(Pessoa pessoa) {
        return new PessoaResult(
                pessoa.getId(),
                pessoa.getNome(),
                pessoa.getCpf(),
                pessoa.getDataNascimento(),
                pessoa.getEmail(),
                pessoa.getVersion(),
                pessoa.getCreatedAt(),
                pessoa.getUpdatedAt());
    }

    private static InvalidPessoaDataException invalidCommand() {
        return new InvalidPessoaDataException(Map.of("request", "Dados da Pessoa são obrigatórios"));
    }

    private record NormalizedPessoaData(
            String nome,
            String cpf,
            LocalDate dataNascimento,
            String email
    ) {
    }

    private record ValidatedSearch(String nome, String cpf, Pageable pageable) {
    }
}
