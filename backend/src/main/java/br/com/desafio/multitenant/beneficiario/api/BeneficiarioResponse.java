package br.com.desafio.multitenant.beneficiario.api;

import br.com.desafio.multitenant.beneficiario.application.BeneficiarioResult;
import br.com.desafio.multitenant.beneficiario.domain.StatusBeneficiario;
import br.com.desafio.multitenant.beneficiario.domain.TipoBeneficiario;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.time.OffsetDateTime;

@Schema(description = "Beneficiário pertencente ao tenant selecionado")
public record BeneficiarioResponse(
        @Schema(example = "10") Long id,
        BeneficiarioPessoaResponse pessoa,
        @Schema(example = "ABC-123") String matricula,
        @Schema(example = "TITULAR") TipoBeneficiario tipo,
        @Schema(example = "ATIVO") StatusBeneficiario status,
        @Schema(example = "2026-01-10") LocalDate dataAdesao,
        @Schema(description = "Versão para concorrência otimista", example = "0") Long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {

    public static BeneficiarioResponse from(BeneficiarioResult beneficiario) {
        return new BeneficiarioResponse(
                beneficiario.id(),
                BeneficiarioPessoaResponse.from(beneficiario.pessoa()),
                beneficiario.matricula(),
                beneficiario.tipo(),
                beneficiario.status(),
                beneficiario.dataAdesao(),
                beneficiario.version(),
                beneficiario.createdAt(),
                beneficiario.updatedAt()
        );
    }
}
