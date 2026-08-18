package br.com.desafio.multitenant.beneficiario.api;

import br.com.desafio.multitenant.beneficiario.application.BeneficiarioUpdateCommand;
import br.com.desafio.multitenant.beneficiario.domain.StatusBeneficiario;
import br.com.desafio.multitenant.beneficiario.domain.TipoBeneficiario;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.LocalDate;

@Schema(description = "Dados mutáveis do Beneficiário e sua versão")
public record BeneficiarioUpdateRequest(
        @NotNull(message = "Pessoa é obrigatória")
        @Positive(message = "Pessoa deve possuir um ID positivo")
        @Schema(example = "1")
        Long pessoaId,

        @NotBlank(message = "Matrícula é obrigatória")
        @Schema(description = "Normalizada com trim e uppercase", example = "ABC-123", maxLength = 64)
        String matricula,

        @NotNull(message = "Tipo é obrigatório")
        @Schema(example = "TITULAR")
        TipoBeneficiario tipo,

        @NotNull(message = "Status é obrigatório")
        @Schema(example = "ATIVO")
        StatusBeneficiario status,

        @PastOrPresent(message = "Data de adesão não pode estar no futuro")
        @Schema(example = "2026-01-10")
        LocalDate dataAdesao,

        @NotNull(message = "Versão é obrigatória")
        @PositiveOrZero(message = "Versão não pode ser negativa")
        @Schema(description = "Versão retornada pela leitura anterior", example = "0")
        Long version
) {

    public BeneficiarioUpdateCommand toCommand() {
        return new BeneficiarioUpdateCommand(
                pessoaId, matricula, tipo, status, dataAdesao, version);
    }
}
