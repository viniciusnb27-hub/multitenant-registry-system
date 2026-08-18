package br.com.desafio.multitenant.beneficiario.application;

import br.com.desafio.multitenant.beneficiario.domain.StatusBeneficiario;
import br.com.desafio.multitenant.beneficiario.domain.TipoBeneficiario;

import java.time.LocalDate;

public record BeneficiarioUpdateCommand(
        Long pessoaId,
        String matricula,
        TipoBeneficiario tipo,
        StatusBeneficiario status,
        LocalDate dataAdesao,
        Long version
) {
}
