package br.com.desafio.multitenant.shared.error;

import io.swagger.v3.oas.annotations.media.Schema;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.Map;

@Schema(
        name = "ApiProblemDetail",
        description = "Erro HTTP padronizado em application/problem+json")
public record ApiProblemDetail(
        @Schema(example = "urn:problem:validation-error") URI type,
        @Schema(example = "Dados inválidos") String title,
        @Schema(example = "400") int status,
        @Schema(example = "A requisição contém campos inválidos.") String detail,
        @Schema(example = "/api/v1/pessoas") URI instance,
        @Schema(example = "VALIDATION_ERROR") String code,
        @Schema(example = "2026-08-18T12:00:00Z") OffsetDateTime timestamp,
        @Schema(example = "d42a6d9c-3461-4c88-92b8-e9d85c78015d") String correlationId,
        @Schema(
                description = "Erros indexados pelo nome do campo; presente quando aplicável",
                example = "{\"cpf\":\"CPF inválido\"}")
        Map<String, String> fieldErrors
) {
}
