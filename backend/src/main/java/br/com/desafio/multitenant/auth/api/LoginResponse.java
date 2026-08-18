package br.com.desafio.multitenant.auth.api;

import br.com.desafio.multitenant.auth.application.AuthenticationResult;
import io.swagger.v3.oas.annotations.media.Schema;

public record LoginResponse(
        @Schema(description = "JWT assinado com HS256", example = "eyJhbGciOiJIUzI1NiJ9...")
        String accessToken,
        @Schema(example = "Bearer")
        String tokenType,
        @Schema(description = "Tempo de validade em segundos", example = "3600")
        long expiresIn,
        AuthenticatedUserResponse user) {

    public static LoginResponse from(AuthenticationResult result) {
        return new LoginResponse(
                result.accessToken(),
                result.tokenType(),
                result.expiresIn(),
                AuthenticatedUserResponse.from(result.user()));
    }

    @Override
    public String toString() {
        return "LoginResponse[accessToken=[REDACTED], tokenType=" + tokenType
                + ", expiresIn=" + expiresIn + ", user=" + user + "]";
    }
}
