package br.com.desafio.multitenant.shared.error;

import br.com.desafio.multitenant.auth.application.InvalidCredentialsException;
import br.com.desafio.multitenant.beneficiario.application.BeneficiarioNotFoundException;
import br.com.desafio.multitenant.beneficiario.application.InvalidBeneficiarioDataException;
import br.com.desafio.multitenant.beneficiario.application.MatriculaAlreadyExistsException;
import br.com.desafio.multitenant.pessoa.application.CpfAlreadyExistsException;
import br.com.desafio.multitenant.pessoa.application.InvalidPessoaDataException;
import br.com.desafio.multitenant.pessoa.application.PessoaInUseException;
import br.com.desafio.multitenant.pessoa.application.PessoaNotFoundException;
import br.com.desafio.multitenant.pessoa.application.StaleResourceException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final ProblemDetailsFactory problemDetailsFactory;

    public GlobalExceptionHandler(ProblemDetailsFactory problemDetailsFactory) {
        this.problemDetailsFactory = problemDetailsFactory;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors().forEach(error ->
                fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage())
        );
        return response(problemDetailsFactory.createValidationProblem(request, fieldErrors));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolation(
            ConstraintViolationException exception,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        exception.getConstraintViolations().forEach(violation ->
                fieldErrors.putIfAbsent(
                        leafFieldName(violation.getPropertyPath().toString()),
                        violation.getMessage()
                )
        );
        return response(problemDetailsFactory.createValidationProblem(request, fieldErrors));
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ProblemDetail> handleMethodValidation(
            HandlerMethodValidationException exception,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        exception.getParameterValidationResults().forEach(result -> {
            String parameterName = result.getMethodParameter().getParameterName();
            String field = parameterName == null
                    ? "argument" + result.getMethodParameter().getParameterIndex()
                    : parameterName;
            result.getResolvableErrors().forEach(error ->
                    fieldErrors.putIfAbsent(field, error.getDefaultMessage())
            );
        });
        return response(problemDetailsFactory.createValidationProblem(request, fieldErrors));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemDetail> handleMethodArgumentTypeMismatch(
            MethodArgumentTypeMismatchException exception,
            HttpServletRequest request
    ) {
        return response(problemDetailsFactory.createValidationProblem(
                request,
                Map.of(exception.getName(), "Valor inválido")
        ));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> handleUnreadableMessage(
            HttpMessageNotReadableException exception,
            HttpServletRequest request
    ) {
        ProblemDetail problemDetail = problemDetailsFactory.create(
                request,
                HttpStatus.BAD_REQUEST,
                "urn:problem:invalid-json",
                "JSON inválido",
                "O corpo da requisição contém JSON inválido.",
                "INVALID_JSON"
        );
        return response(problemDetail);
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ProblemDetail> handleInvalidCredentials(
            InvalidCredentialsException exception,
            HttpServletRequest request
    ) {
        ProblemDetail problemDetail = problemDetailsFactory.create(
                request,
                HttpStatus.UNAUTHORIZED,
                "urn:problem:invalid-credentials",
                "Credenciais inválidas",
                "Usuário ou senha inválidos.",
                "INVALID_CREDENTIALS"
        );
        return response(problemDetail);
    }

    @ExceptionHandler(InvalidPessoaDataException.class)
    public ResponseEntity<ProblemDetail> handleInvalidPessoaData(
            InvalidPessoaDataException exception,
            HttpServletRequest request
    ) {
        return response(problemDetailsFactory.createValidationProblem(
                request,
                exception.getFieldErrors()
        ));
    }

    @ExceptionHandler(InvalidBeneficiarioDataException.class)
    public ResponseEntity<ProblemDetail> handleInvalidBeneficiarioData(
            InvalidBeneficiarioDataException exception,
            HttpServletRequest request
    ) {
        return response(problemDetailsFactory.createValidationProblem(
                request,
                exception.getFieldErrors()
        ));
    }

    @ExceptionHandler(PessoaNotFoundException.class)
    public ResponseEntity<ProblemDetail> handlePessoaNotFound(
            PessoaNotFoundException exception,
            HttpServletRequest request
    ) {
        return response(problemDetailsFactory.create(
                request,
                HttpStatus.NOT_FOUND,
                "urn:problem:person-not-found",
                "Pessoa não encontrada",
                exception.getMessage(),
                "PERSON_NOT_FOUND"
        ));
    }

    @ExceptionHandler(BeneficiarioNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleBeneficiarioNotFound(
            BeneficiarioNotFoundException exception,
            HttpServletRequest request
    ) {
        return response(problemDetailsFactory.create(
                request,
                HttpStatus.NOT_FOUND,
                "urn:problem:beneficiary-not-found",
                "Beneficiário não encontrado",
                exception.getMessage(),
                "BENEFICIARY_NOT_FOUND"
        ));
    }

    @ExceptionHandler(CpfAlreadyExistsException.class)
    public ResponseEntity<ProblemDetail> handleCpfAlreadyExists(
            CpfAlreadyExistsException exception,
            HttpServletRequest request
    ) {
        return response(problemDetailsFactory.create(
                request,
                HttpStatus.CONFLICT,
                "urn:problem:cpf-already-exists",
                "CPF já cadastrado",
                exception.getMessage(),
                "CPF_ALREADY_EXISTS"
        ));
    }

    @ExceptionHandler(MatriculaAlreadyExistsException.class)
    public ResponseEntity<ProblemDetail> handleMatriculaAlreadyExists(
            MatriculaAlreadyExistsException exception,
            HttpServletRequest request
    ) {
        return response(problemDetailsFactory.create(
                request,
                HttpStatus.CONFLICT,
                "urn:problem:matricula-already-exists",
                "Matrícula já cadastrada",
                exception.getMessage(),
                "MATRICULA_ALREADY_EXISTS"
        ));
    }

    @ExceptionHandler(PessoaInUseException.class)
    public ResponseEntity<ProblemDetail> handlePessoaInUse(
            PessoaInUseException exception,
            HttpServletRequest request
    ) {
        return response(problemDetailsFactory.create(
                request,
                HttpStatus.CONFLICT,
                "urn:problem:person-in-use",
                "Pessoa em uso",
                exception.getMessage(),
                "PERSON_IN_USE"
        ));
    }

    @ExceptionHandler({
            StaleResourceException.class,
            OptimisticLockingFailureException.class
    })
    public ResponseEntity<ProblemDetail> handleStaleResource(
            RuntimeException exception,
            HttpServletRequest request
    ) {
        return response(problemDetailsFactory.create(
                request,
                HttpStatus.CONFLICT,
                "urn:problem:stale-resource",
                "Recurso desatualizado",
                "O recurso foi alterado por outra operação. Recarregue os dados e tente novamente.",
                "STALE_RESOURCE"
        ));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(
            AccessDeniedException exception,
            HttpServletRequest request
    ) {
        return response(problemDetailsFactory.create(
                request,
                HttpStatus.FORBIDDEN,
                "urn:problem:access-denied",
                "Acesso negado",
                "O usuário autenticado não possui permissão para esta operação.",
                "ACCESS_DENIED"
        ));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> handleDataIntegrityViolation(
            DataIntegrityViolationException exception,
            HttpServletRequest request
    ) {
        return response(problemDetailsFactory.create(
                request,
                HttpStatus.CONFLICT,
                "urn:problem:data-integrity-violation",
                "Conflito de integridade",
                "A operação não pôde ser concluída devido a um conflito de integridade dos dados.",
                "DATA_INTEGRITY_VIOLATION"
        ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpectedException(
            Exception exception,
            HttpServletRequest request
    ) {
        String correlationId = problemDetailsFactory.resolveCorrelationId(request);
        LOGGER.error("Erro inesperado. correlationId={}", correlationId, exception);
        return response(problemDetailsFactory.create(
                request,
                HttpStatus.INTERNAL_SERVER_ERROR,
                "urn:problem:internal-error",
                "Erro interno",
                "Ocorreu um erro inesperado. Tente novamente mais tarde.",
                "INTERNAL_ERROR"
        ));
    }

    private static ResponseEntity<ProblemDetail> response(ProblemDetail problemDetail) {
        return ResponseEntity.status(problemDetail.getStatus())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problemDetail);
    }

    private static String leafFieldName(String propertyPath) {
        int separator = propertyPath.lastIndexOf('.');
        return separator < 0 ? propertyPath : propertyPath.substring(separator + 1);
    }
}
