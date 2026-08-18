package br.com.desafio.multitenant.tenant.api;

import java.util.List;

public record TenantsResponse(List<TenantSummaryResponse> tenants) {

    public TenantsResponse {
        tenants = List.copyOf(tenants);
    }
}
