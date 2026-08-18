package br.com.desafio.multitenant.beneficiario.application;

import br.com.desafio.multitenant.beneficiario.domain.StatusBeneficiario;
import br.com.desafio.multitenant.beneficiario.domain.TipoBeneficiario;

import java.time.LocalDate;
import java.time.OffsetDateTime;

public record BeneficiarioResult(
        Long id,
        BeneficiarioPessoaResult pessoa,
        String matricula,
        TipoBeneficiario tipo,
        StatusBeneficiario status,
        LocalDate dataAdesao,
        Long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
