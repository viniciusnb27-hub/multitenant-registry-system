package br.com.desafio.multitenant.auth.api;

import br.com.desafio.multitenant.auth.application.AuthenticatedUser;
import br.com.desafio.multitenant.auth.domain.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

public record AuthenticatedUserResponse(
        @Schema(example = "2")
        Long id,
        @Schema(example = "Osvaldo")
        String nome,
        @Schema(example = "osvaldo")
        String username,
        @Schema(example = "[\"TENANT_OPERATOR\"]")
        List<String> roles,
        List<AuthenticatedTenantResponse> tenants) {

    public AuthenticatedUserResponse {
        roles = List.copyOf(roles);
        tenants = List.copyOf(tenants);
    }

    public static AuthenticatedUserResponse from(AuthenticatedUser user) {
        return new AuthenticatedUserResponse(
                user.id(),
                user.nome(),
                user.username(),
                user.roles().stream().map(UserRole::name).toList(),
                user.tenants().stream().map(AuthenticatedTenantResponse::from).toList());
    }
}
