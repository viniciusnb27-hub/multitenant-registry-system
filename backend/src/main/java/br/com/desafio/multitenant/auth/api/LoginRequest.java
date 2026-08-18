package br.com.desafio.multitenant.auth.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @Schema(example = "osvaldo")
        @NotBlank(message = "Username é obrigatório")
        @Size(max = 100, message = "Username deve ter no máximo 100 caracteres")
        String username,

        @Schema(example = "Osvaldo@123", format = "password")
        @NotBlank(message = "Senha é obrigatória")
        @Size(max = 200, message = "Senha deve ter no máximo 200 caracteres")
        String password) {

    @Override
    public String toString() {
        return "LoginRequest[username=" + username + ", password=[REDACTED]]";
    }
}
