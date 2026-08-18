package br.com.desafio.multitenant.tenant.api;

import br.com.desafio.multitenant.tenant.application.TenantQueryService;
import br.com.desafio.multitenant.shared.error.ApiProblemDetail;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tenants")
public class TenantController {

    private final TenantQueryService tenantQueryService;

    public TenantController(TenantQueryService tenantQueryService) {
        this.tenantQueryService = tenantQueryService;
    }

    @GetMapping
    @Operation(summary = "Lista os tenants ativos autorizados pelas claims do JWT")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Tenants ativos e autorizados"),
            @ApiResponse(
                    responseCode = "401",
                    description = "Token ausente, inválido ou expirado",
                    content = @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemDetail.class),
                            examples = @ExampleObject(value = """
                                    {"type":"urn:problem:authentication-required","title":"Autenticação necessária","status":401,"detail":"É necessário informar um token válido.","instance":"/api/v1/tenants","code":"AUTHENTICATION_REQUIRED","timestamp":"2026-08-18T12:00:00Z","correlationId":"abc-123"}
                                    """))),
            @ApiResponse(
                    responseCode = "403",
                    description = "Acesso negado",
                    content = @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemDetail.class))),
            @ApiResponse(
                    responseCode = "500",
                    description = "Erro interno sem exposição de detalhes",
                    content = @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ApiProblemDetail.class)))
    })
    public TenantsResponse findAuthorizedTenants(@AuthenticationPrincipal Jwt jwt) {
        var tenants = tenantQueryService.findAuthorizedActiveTenants(jwt)
                .stream()
                .map(TenantSummaryResponse::from)
                .toList();
        return new TenantsResponse(tenants);
    }
}
