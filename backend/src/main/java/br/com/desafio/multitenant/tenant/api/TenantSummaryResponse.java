package br.com.desafio.multitenant.tenant.api;

import br.com.desafio.multitenant.tenant.application.TenantSummary;
import io.swagger.v3.oas.annotations.media.Schema;

public record TenantSummaryResponse(
        @Schema(example = "unimed-curitiba") String id,
        @Schema(example = "Unimed Curitiba") String nome) {

    public static TenantSummaryResponse from(TenantSummary tenant) {
        return new TenantSummaryResponse(tenant.id(), tenant.nome());
    }
}
