package br.com.desafio.multitenant.beneficiario.api;

import br.com.desafio.multitenant.beneficiario.application.BeneficiarioSearchCriteria;
import br.com.desafio.multitenant.beneficiario.application.BeneficiarioService;
import br.com.desafio.multitenant.beneficiario.domain.StatusBeneficiario;
import br.com.desafio.multitenant.shared.config.OpenApiConfiguration;
import br.com.desafio.multitenant.shared.error.ApiProblemDetail;
import br.com.desafio.multitenant.shared.pagination.PageResponse;
import br.com.desafio.multitenant.tenant.infrastructure.TenantContextFilter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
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
@RequestMapping(path = "/api/v1/beneficiarios", produces = MediaType.APPLICATION_JSON_VALUE)
@Validated
@Tag(
        name = "Beneficiários",
        description = "CRUD isolado pelo tenant autorizado no JWT e selecionado por X-Tenant-ID")
@SecurityRequirement(name = OpenApiConfiguration.BEARER_AUTH)
public class BeneficiarioController {

    private static final String VALIDATION_EXAMPLE = """
            {"type":"urn:problem:validation-error","title":"Dados inválidos","status":400,"detail":"A requisição contém campos inválidos.","instance":"/api/v1/beneficiarios","code":"VALIDATION_ERROR","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123","fieldErrors":{"matricula":"Matrícula é obrigatória"}}
            """;
    private static final String INVALID_JSON_EXAMPLE = """
            {"type":"urn:problem:invalid-json","title":"JSON inválido","status":400,"detail":"O corpo da requisição contém JSON inválido.","instance":"/api/v1/beneficiarios","code":"INVALID_JSON","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
            """;
    private static final String TENANT_REQUIRED_EXAMPLE = """
            {"type":"urn:problem:tenant-required","title":"Tenant obrigatório","status":400,"detail":"O header X-Tenant-ID é obrigatório.","instance":"/api/v1/beneficiarios","code":"TENANT_REQUIRED","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
            """;
    private static final String INVALID_TENANT_EXAMPLE = """
            {"type":"urn:problem:invalid-tenant","title":"Tenant inválido","status":400,"detail":"O header X-Tenant-ID deve conter um único identificador válido.","instance":"/api/v1/beneficiarios","code":"INVALID_TENANT","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
            """;
    private static final String UNAUTHORIZED_EXAMPLE = """
            {"type":"urn:problem:authentication-required","title":"Autenticação necessária","status":401,"detail":"É necessário informar um token válido.","instance":"/api/v1/beneficiarios","code":"AUTHENTICATION_REQUIRED","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
            """;
    private static final String ACCESS_DENIED_EXAMPLE = """
            {"type":"urn:problem:access-denied","title":"Acesso negado","status":403,"detail":"O usuário autenticado não possui permissão para esta operação.","instance":"/api/v1/beneficiarios","code":"ACCESS_DENIED","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
            """;
    private static final String TENANT_ACCESS_DENIED_EXAMPLE = """
            {"type":"urn:problem:tenant-access-denied","title":"Acesso ao tenant negado","status":403,"detail":"O usuário não possui acesso ao tenant selecionado.","instance":"/api/v1/beneficiarios","code":"TENANT_ACCESS_DENIED","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
            """;
    private static final String PERSON_NOT_FOUND_EXAMPLE = """
            {"type":"urn:problem:person-not-found","title":"Pessoa não encontrada","status":404,"detail":"A Pessoa informada não foi encontrada.","instance":"/api/v1/beneficiarios","code":"PERSON_NOT_FOUND","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
            """;
    private static final String BENEFICIARY_NOT_FOUND_EXAMPLE = """
            {"type":"urn:problem:beneficiary-not-found","title":"Beneficiário não encontrado","status":404,"detail":"O Beneficiário informado não foi encontrado.","instance":"/api/v1/beneficiarios/10","code":"BENEFICIARY_NOT_FOUND","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
            """;
    private static final String MATRICULA_CONFLICT_EXAMPLE = """
            {"type":"urn:problem:matricula-already-exists","title":"Matrícula já cadastrada","status":409,"detail":"Já existe um Beneficiário com esta matrícula no tenant selecionado.","instance":"/api/v1/beneficiarios","code":"MATRICULA_ALREADY_EXISTS","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
            """;
    private static final String STALE_RESOURCE_EXAMPLE = """
            {"type":"urn:problem:stale-resource","title":"Recurso desatualizado","status":409,"detail":"O recurso foi alterado por outra operação. Recarregue os dados e tente novamente.","instance":"/api/v1/beneficiarios/10","code":"STALE_RESOURCE","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
            """;
    private static final String INTERNAL_ERROR_EXAMPLE = """
            {"type":"urn:problem:internal-error","title":"Erro interno","status":500,"detail":"Ocorreu um erro inesperado. Tente novamente mais tarde.","instance":"/api/v1/beneficiarios","code":"INTERNAL_ERROR","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
            """;

    private final BeneficiarioService beneficiarioService;

    public BeneficiarioController(BeneficiarioService beneficiarioService) {
        this.beneficiarioService = beneficiarioService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Cria um Beneficiário no tenant selecionado",
            parameters = @Parameter(
                    name = TenantContextFilter.TENANT_HEADER,
                    in = ParameterIn.HEADER,
                    required = true,
                    description = "Tenant ativo autorizado nas claims do JWT",
                    example = "unimed-curitiba"))
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Beneficiário criado",
                    headers = @Header(
                            name = "Location",
                            description = "URI do Beneficiário criado",
                            schema = @Schema(type = "string", format = "uri")),
                    content = @Content(schema = @Schema(implementation = BeneficiarioResponse.class))),
            @ApiResponse(
                    responseCode = "400",
                    description = "Payload ou tenant inválido",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = {
                                    @ExampleObject(name = "validacao", value = VALIDATION_EXAMPLE),
                                    @ExampleObject(name = "jsonInvalido", value = INVALID_JSON_EXAMPLE),
                                    @ExampleObject(name = "tenantObrigatorio", value = TENANT_REQUIRED_EXAMPLE),
                                    @ExampleObject(name = "tenantInvalido", value = INVALID_TENANT_EXAMPLE)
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
                    description = "Role ou tenant não autorizado",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = {
                                    @ExampleObject(name = "roleInsuficiente", value = ACCESS_DENIED_EXAMPLE),
                                    @ExampleObject(name = "tenantNegado", value = TENANT_ACCESS_DENIED_EXAMPLE)
                            })),
            @ApiResponse(
                    responseCode = "404",
                    description = "Pessoa global inexistente",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = PERSON_NOT_FOUND_EXAMPLE))),
            @ApiResponse(
                    responseCode = "409",
                    description = "Matrícula já cadastrada no tenant",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = MATRICULA_CONFLICT_EXAMPLE))),
            @ApiResponse(
                    responseCode = "500",
                    description = "Erro interno sem exposição de detalhes",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = INTERNAL_ERROR_EXAMPLE)))
    })
    public ResponseEntity<BeneficiarioResponse> create(
            @Valid @RequestBody BeneficiarioCreateRequest request
    ) {
        BeneficiarioResponse created = BeneficiarioResponse.from(
                beneficiarioService.create(request.toCommand()));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @Operation(
            summary = "Lista Beneficiários do tenant selecionado",
            parameters = @Parameter(
                    name = TenantContextFilter.TENANT_HEADER,
                    in = ParameterIn.HEADER,
                    required = true,
                    description = "Tenant ativo autorizado nas claims do JWT",
                    example = "unimed-curitiba"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Página de Beneficiários do tenant"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Filtros, paginação ou tenant inválidos",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = {
                                    @ExampleObject(name = "validacao", value = VALIDATION_EXAMPLE),
                                    @ExampleObject(name = "tenantObrigatorio", value = TENANT_REQUIRED_EXAMPLE),
                                    @ExampleObject(name = "tenantInvalido", value = INVALID_TENANT_EXAMPLE)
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
                    description = "Role ou tenant não autorizado",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = {
                                    @ExampleObject(name = "roleInsuficiente", value = ACCESS_DENIED_EXAMPLE),
                                    @ExampleObject(name = "tenantNegado", value = TENANT_ACCESS_DENIED_EXAMPLE)
                            })),
            @ApiResponse(
                    responseCode = "500",
                    description = "Erro interno",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = INTERNAL_ERROR_EXAMPLE)))
    })
    public PageResponse<BeneficiarioResponse> findAll(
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
            @Parameter(description = "Trecho literal do nome da Pessoa", example = "joão")
            String nome,

            @RequestParam(required = false)
            @Parameter(description = "Status do Beneficiário", example = "ATIVO")
            StatusBeneficiario status,

            @RequestParam(required = false)
            @Parameter(
                    description = "Trecho literal da matrícula",
                    example = "ABC",
                    schema = @Schema(maxLength = 64))
            String matricula,

            @RequestParam(defaultValue = "nome,asc")
            @Parameter(
                    description = "Campo e direção: nome, matricula, status, dataAdesao ou createdAt; asc ou desc",
                    example = "nome,asc")
            String sort
    ) {
        var result = beneficiarioService.findAll(new BeneficiarioSearchCriteria(
                page, size, nome, status, matricula, sort));
        return PageResponse.from(result, BeneficiarioResponse::from);
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Consulta um Beneficiário do tenant por ID",
            description = "IDs pertencentes a outro tenant retornam o mesmo 404 de um ID inexistente",
            parameters = @Parameter(
                    name = TenantContextFilter.TENANT_HEADER,
                    in = ParameterIn.HEADER,
                    required = true,
                    description = "Tenant ativo autorizado nas claims do JWT",
                    example = "unimed-curitiba"))
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Beneficiário encontrado",
                    content = @Content(schema = @Schema(implementation = BeneficiarioResponse.class))),
            @ApiResponse(
                    responseCode = "400",
                    description = "ID ou tenant inválido",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = {
                                    @ExampleObject(name = "validacao", value = VALIDATION_EXAMPLE),
                                    @ExampleObject(name = "tenantObrigatorio", value = TENANT_REQUIRED_EXAMPLE),
                                    @ExampleObject(name = "tenantInvalido", value = INVALID_TENANT_EXAMPLE)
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
                    description = "Role ou tenant não autorizado",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = {
                                    @ExampleObject(name = "roleInsuficiente", value = ACCESS_DENIED_EXAMPLE),
                                    @ExampleObject(name = "tenantNegado", value = TENANT_ACCESS_DENIED_EXAMPLE)
                            })),
            @ApiResponse(
                    responseCode = "404",
                    description = "Beneficiário inexistente ou pertencente a outro tenant",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = BENEFICIARY_NOT_FOUND_EXAMPLE))),
            @ApiResponse(
                    responseCode = "500",
                    description = "Erro interno",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = INTERNAL_ERROR_EXAMPLE)))
    })
    public BeneficiarioResponse findById(
            @PathVariable @Positive(message = "ID deve ser positivo") Long id
    ) {
        return BeneficiarioResponse.from(beneficiarioService.findById(id));
    }

    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Atualiza um Beneficiário do tenant",
            description = "O tenant é imutável e vem exclusivamente do contexto validado",
            parameters = @Parameter(
                    name = TenantContextFilter.TENANT_HEADER,
                    in = ParameterIn.HEADER,
                    required = true,
                    description = "Tenant ativo autorizado nas claims do JWT",
                    example = "unimed-curitiba"))
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Beneficiário atualizado",
                    content = @Content(schema = @Schema(implementation = BeneficiarioResponse.class))),
            @ApiResponse(
                    responseCode = "400",
                    description = "Payload, ID ou tenant inválido",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = {
                                    @ExampleObject(name = "validacao", value = VALIDATION_EXAMPLE),
                                    @ExampleObject(name = "jsonInvalido", value = INVALID_JSON_EXAMPLE),
                                    @ExampleObject(name = "tenantObrigatorio", value = TENANT_REQUIRED_EXAMPLE),
                                    @ExampleObject(name = "tenantInvalido", value = INVALID_TENANT_EXAMPLE)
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
                    description = "Role ou tenant não autorizado",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = {
                                    @ExampleObject(name = "roleInsuficiente", value = ACCESS_DENIED_EXAMPLE),
                                    @ExampleObject(name = "tenantNegado", value = TENANT_ACCESS_DENIED_EXAMPLE)
                            })),
            @ApiResponse(
                    responseCode = "404",
                    description = "Beneficiário fora do tenant ou Pessoa inexistente",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = {
                                    @ExampleObject(name = "beneficiario", value = BENEFICIARY_NOT_FOUND_EXAMPLE),
                                    @ExampleObject(name = "pessoa", value = PERSON_NOT_FOUND_EXAMPLE)
                            })),
            @ApiResponse(
                    responseCode = "409",
                    description = "Matrícula duplicada ou versão desatualizada",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = {
                                    @ExampleObject(name = "matriculaDuplicada", value = MATRICULA_CONFLICT_EXAMPLE),
                                    @ExampleObject(name = "versaoDesatualizada", value = STALE_RESOURCE_EXAMPLE)
                            })),
            @ApiResponse(
                    responseCode = "500",
                    description = "Erro interno",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = INTERNAL_ERROR_EXAMPLE)))
    })
    public BeneficiarioResponse update(
            @PathVariable @Positive(message = "ID deve ser positivo") Long id,
            @Valid @RequestBody BeneficiarioUpdateRequest request
    ) {
        return BeneficiarioResponse.from(
                beneficiarioService.update(id, request.toCommand()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            summary = "Exclui um Beneficiário do tenant",
            description = "O registro é carregado sempre por ID e tenant selecionado",
            parameters = @Parameter(
                    name = TenantContextFilter.TENANT_HEADER,
                    in = ParameterIn.HEADER,
                    required = true,
                    description = "Tenant ativo autorizado nas claims do JWT",
                    example = "unimed-curitiba"))
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Beneficiário excluído"),
            @ApiResponse(
                    responseCode = "400",
                    description = "ID ou tenant inválido",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = {
                                    @ExampleObject(name = "validacao", value = VALIDATION_EXAMPLE),
                                    @ExampleObject(name = "tenantObrigatorio", value = TENANT_REQUIRED_EXAMPLE),
                                    @ExampleObject(name = "tenantInvalido", value = INVALID_TENANT_EXAMPLE)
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
                    description = "Role ou tenant não autorizado",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = {
                                    @ExampleObject(name = "roleInsuficiente", value = ACCESS_DENIED_EXAMPLE),
                                    @ExampleObject(name = "tenantNegado", value = TENANT_ACCESS_DENIED_EXAMPLE)
                            })),
            @ApiResponse(
                    responseCode = "404",
                    description = "Beneficiário inexistente ou pertencente a outro tenant",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = BENEFICIARY_NOT_FOUND_EXAMPLE))),
            @ApiResponse(
                    responseCode = "409",
                    description = "Concorrência otimista detectada",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = STALE_RESOURCE_EXAMPLE))),
            @ApiResponse(
                    responseCode = "500",
                    description = "Erro interno",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = INTERNAL_ERROR_EXAMPLE)))
    })
    public void delete(@PathVariable @Positive(message = "ID deve ser positivo") Long id) {
        beneficiarioService.delete(id);
    }
}
