package br.com.desafio.multitenant.beneficiario.application;

import br.com.desafio.multitenant.beneficiario.domain.StatusBeneficiario;

public record BeneficiarioSearchCriteria(
        int page,
        int size,
        String nome,
        StatusBeneficiario status,
        String matricula,
        String sort
) {
}
