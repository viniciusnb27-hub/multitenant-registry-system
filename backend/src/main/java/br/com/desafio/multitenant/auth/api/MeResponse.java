package br.com.desafio.multitenant.auth.api;

import br.com.desafio.multitenant.auth.application.AuthenticatedUser;

public record MeResponse(AuthenticatedUserResponse user) {

    public static MeResponse from(AuthenticatedUser user) {
        return new MeResponse(AuthenticatedUserResponse.from(user));
    }
}
