package br.com.desafio.multitenant.auth.api;

import br.com.desafio.multitenant.tenant.application.TenantSummary;
import io.swagger.v3.oas.annotations.media.Schema;

public record AuthenticatedTenantResponse(
        @Schema(example = "unimed-curitiba") String id,
        @Schema(example = "Unimed Curitiba") String nome) {

    public static AuthenticatedTenantResponse from(TenantSummary tenant) {
        return new AuthenticatedTenantResponse(tenant.id(), tenant.nome());
    }
}
