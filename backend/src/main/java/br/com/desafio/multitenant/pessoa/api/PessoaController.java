package br.com.desafio.multitenant.pessoa.api;

import br.com.desafio.multitenant.pessoa.application.PessoaSearchCriteria;
import br.com.desafio.multitenant.pessoa.application.PessoaService;
import br.com.desafio.multitenant.shared.config.OpenApiConfiguration;
import br.com.desafio.multitenant.shared.error.ApiProblemDetail;
import br.com.desafio.multitenant.shared.pagination.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping(path = "/api/v1/pessoas", produces = MediaType.APPLICATION_JSON_VALUE)
@Validated
@Tag(name = "Pessoas", description = "Cadastro global de Pessoas, sem escopo de tenant")
@SecurityRequirement(name = OpenApiConfiguration.BEARER_AUTH)
public class PessoaController {

    private static final String VALIDATION_EXAMPLE = """
            {"type":"urn:problem:validation-error","title":"Dados inválidos","status":400,"detail":"A requisição contém campos inválidos.","instance":"/api/v1/pessoas","code":"VALIDATION_ERROR","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123","fieldErrors":{"cpf":"CPF inválido"}}
            """;
    private static final String INVALID_JSON_EXAMPLE = """
            {"type":"urn:problem:invalid-json","title":"JSON inválido","status":400,"detail":"O corpo da requisição contém JSON inválido.","instance":"/api/v1/pessoas","code":"INVALID_JSON","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
            """;
    private static final String UNAUTHORIZED_EXAMPLE = """
            {"type":"urn:problem:authentication-required","title":"Autenticação necessária","status":401,"detail":"É necessário informar um token válido.","instance":"/api/v1/pessoas","code":"AUTHENTICATION_REQUIRED","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
            """;
    private static final String FORBIDDEN_EXAMPLE = """
            {"type":"urn:problem:access-denied","title":"Acesso negado","status":403,"detail":"O usuário autenticado não possui permissão para esta operação.","instance":"/api/v1/pessoas","code":"ACCESS_DENIED","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
            """;
    private static final String NOT_FOUND_EXAMPLE = """
            {"type":"urn:problem:person-not-found","title":"Pessoa não encontrada","status":404,"detail":"A Pessoa informada não foi encontrada.","instance":"/api/v1/pessoas/99","code":"PERSON_NOT_FOUND","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
            """;
    private static final String CONFLICT_EXAMPLE = """
            {"type":"urn:problem:cpf-already-exists","title":"CPF já cadastrado","status":409,"detail":"Já existe uma Pessoa com este CPF.","instance":"/api/v1/pessoas","code":"CPF_ALREADY_EXISTS","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
            """;
    private static final String STALE_RESOURCE_EXAMPLE = """
            {"type":"urn:problem:stale-resource","title":"Recurso desatualizado","status":409,"detail":"O recurso foi alterado por outra operação. Recarregue os dados e tente novamente.","instance":"/api/v1/pessoas/1","code":"STALE_RESOURCE","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
            """;
    private static final String PERSON_IN_USE_EXAMPLE = """
            {"type":"urn:problem:person-in-use","title":"Pessoa em uso","status":409,"detail":"A Pessoa está vinculada a um Beneficiário e não pode ser excluída.","instance":"/api/v1/pessoas/1","code":"PERSON_IN_USE","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
            """;
    private static final String INTERNAL_ERROR_EXAMPLE = """
            {"type":"urn:problem:internal-error","title":"Erro interno","status":500,"detail":"Ocorreu um erro inesperado. Tente novamente mais tarde.","instance":"/api/v1/pessoas","code":"INTERNAL_ERROR","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
            """;

    private final PessoaService pessoaService;

    public PessoaController(PessoaService pessoaService) {
        this.pessoaService = pessoaService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Cria uma Pessoa global", description = "Operação restrita a GLOBAL_ADMIN")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Pessoa criada",
                    headers = @Header(
                            name = "Location",
                            description = "URI da Pessoa criada",
                            schema = @Schema(type = "string", format = "uri")),
                    content = @Content(schema = @Schema(implementation = PessoaResponse.class))),
            @ApiResponse(
                    responseCode = "400",
                    description = "Dados ou JSON inválidos",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = {
                                    @ExampleObject(name = "validacao", value = VALIDATION_EXAMPLE),
                                    @ExampleObject(name = "jsonInvalido", value = INVALID_JSON_EXAMPLE)
                            })),
            @ApiResponse(
                    responseCode = "401",
                    description = "Autenticação necessária",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = UNAUTHORIZED_EXAMPLE))),
            @ApiResponse(
                    responseCode = "403",
                    description = "Apenas GLOBAL_ADMIN pode criar Pessoas",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = FORBIDDEN_EXAMPLE))),
            @ApiResponse(
                    responseCode = "409",
                    description = "CPF já cadastrado",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = CONFLICT_EXAMPLE))),
            @ApiResponse(
                    responseCode = "500",
                    description = "Erro interno sem exposição de detalhes",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = INTERNAL_ERROR_EXAMPLE)))
    })
    public ResponseEntity<PessoaResponse> create(@Valid @RequestBody PessoaCreateRequest request) {
        PessoaResponse created = PessoaResponse.from(pessoaService.create(request.toCommand()));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @Operation(summary = "Lista Pessoas globais com filtros e paginação")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Página de Pessoas"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Paginação, filtros ou ordenação inválidos",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = VALIDATION_EXAMPLE))),
            @ApiResponse(
                    responseCode = "401",
                    description = "Autenticação necessária",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = UNAUTHORIZED_EXAMPLE))),
            @ApiResponse(
                    responseCode = "500",
                    description = "Erro interno sem exposição de detalhes",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = INTERNAL_ERROR_EXAMPLE)))
    })
    public PageResponse<PessoaResponse> findAll(
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Página não pode ser negativa")
            @Parameter(description = "Índice da página, iniciado em zero", example = "0")
            int page,

            @RequestParam(defaultValue = "20")
            @Min(value = 1, message = "Tamanho da página deve ser no mínimo 1")
            @Max(value = 100, message = "Tamanho máximo da página é 100")
            @Parameter(description = "Quantidade de itens, entre 1 e 100", example = "20")
            int size,

            @RequestParam(required = false)
            @Parameter(
                    description = "Trecho do nome após trim, sem diferenciação de maiúsculas",
                    example = "vinicius",
                    schema = @Schema(maxLength = 150))
            String nome,

            @RequestParam(required = false)
            @Parameter(
                    description = "Trecho do CPF, formatado ou não; espaços externos são ignorados",
                    example = "123",
                    schema = @Schema(maxLength = 14))
            String cpf,

            @RequestParam(defaultValue = "nome,asc")
            @Size(max = 32, message = "Ordenação deve possuir no máximo 32 caracteres")
            @Parameter(
                    description = "Campo e direção: nome, cpf ou createdAt; asc ou desc",
                    example = "nome,asc")
            String sort
    ) {
        var result = pessoaService.findAll(new PessoaSearchCriteria(page, size, nome, cpf, sort));
        return PageResponse.from(result, PessoaResponse::from);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta uma Pessoa global por ID")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Pessoa encontrada",
                    content = @Content(schema = @Schema(implementation = PessoaResponse.class))),
            @ApiResponse(
                    responseCode = "400",
                    description = "ID inválido",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = VALIDATION_EXAMPLE))),
            @ApiResponse(
                    responseCode = "401",
                    description = "Autenticação necessária",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = UNAUTHORIZED_EXAMPLE))),
            @ApiResponse(
                    responseCode = "404",
                    description = "Pessoa inexistente",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = NOT_FOUND_EXAMPLE))),
            @ApiResponse(
                    responseCode = "500",
                    description = "Erro interno sem exposição de detalhes",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = INTERNAL_ERROR_EXAMPLE)))
    })
    public PessoaResponse findById(
            @PathVariable @Positive(message = "ID deve ser positivo") Long id
    ) {
        return PessoaResponse.from(pessoaService.findById(id));
    }

    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Atualiza uma Pessoa global", description = "Operação restrita a GLOBAL_ADMIN")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Pessoa atualizada",
                    content = @Content(schema = @Schema(implementation = PessoaResponse.class))),
            @ApiResponse(
                    responseCode = "400",
                    description = "Dados ou JSON inválidos",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = {
                                    @ExampleObject(name = "validacao", value = VALIDATION_EXAMPLE),
                                    @ExampleObject(name = "jsonInvalido", value = INVALID_JSON_EXAMPLE)
                            })),
            @ApiResponse(
                    responseCode = "401",
                    description = "Autenticação necessária",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = UNAUTHORIZED_EXAMPLE))),
            @ApiResponse(
                    responseCode = "403",
                    description = "Apenas GLOBAL_ADMIN pode atualizar Pessoas",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = FORBIDDEN_EXAMPLE))),
            @ApiResponse(
                    responseCode = "404",
                    description = "Pessoa inexistente",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = NOT_FOUND_EXAMPLE))),
            @ApiResponse(
                    responseCode = "409",
                    description = "CPF duplicado ou versão desatualizada",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = {
                                    @ExampleObject(name = "cpfDuplicado", value = CONFLICT_EXAMPLE),
                                    @ExampleObject(name = "versaoDesatualizada", value = STALE_RESOURCE_EXAMPLE)
                            })),
            @ApiResponse(
                    responseCode = "500",
                    description = "Erro interno sem exposição de detalhes",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = INTERNAL_ERROR_EXAMPLE)))
    })
    public PessoaResponse update(
            @PathVariable @Positive(message = "ID deve ser positivo") Long id,
            @Valid @RequestBody PessoaUpdateRequest request
    ) {
        return PessoaResponse.from(pessoaService.update(id, request.toCommand()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Exclui uma Pessoa global", description = "Operação restrita a GLOBAL_ADMIN")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Pessoa excluída"),
            @ApiResponse(
                    responseCode = "400",
                    description = "ID inválido",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = VALIDATION_EXAMPLE))),
            @ApiResponse(
                    responseCode = "401",
                    description = "Autenticação necessária",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = UNAUTHORIZED_EXAMPLE))),
            @ApiResponse(
                    responseCode = "403",
                    description = "Apenas GLOBAL_ADMIN pode excluir Pessoas",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = FORBIDDEN_EXAMPLE))),
            @ApiResponse(
                    responseCode = "404",
                    description = "Pessoa inexistente",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = NOT_FOUND_EXAMPLE))),
            @ApiResponse(
                    responseCode = "409",
                    description = "Pessoa vinculada a Beneficiário ou conflito concorrente",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = {
                                    @ExampleObject(name = "pessoaEmUso", value = PERSON_IN_USE_EXAMPLE),
                                    @ExampleObject(name = "versaoDesatualizada", value = STALE_RESOURCE_EXAMPLE)
                            })),
            @ApiResponse(
                    responseCode = "500",
                    description = "Erro interno sem exposição de detalhes",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = INTERNAL_ERROR_EXAMPLE)))
    })
    public void delete(@PathVariable @Positive(message = "ID deve ser positivo") Long id) {
        pessoaService.delete(id);
    }
}
