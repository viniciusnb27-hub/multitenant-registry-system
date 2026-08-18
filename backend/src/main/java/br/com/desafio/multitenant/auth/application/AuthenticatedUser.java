package br.com.desafio.multitenant.auth.application;

import br.com.desafio.multitenant.auth.domain.UserRole;
import br.com.desafio.multitenant.tenant.application.TenantSummary;

import java.util.List;

public record AuthenticatedUser(
        Long id,
        String nome,
        String username,
        List<UserRole> roles,
        List<TenantSummary> tenants) {

    public AuthenticatedUser {
        roles = List.copyOf(roles);
        tenants = List.copyOf(tenants);
    }
}
