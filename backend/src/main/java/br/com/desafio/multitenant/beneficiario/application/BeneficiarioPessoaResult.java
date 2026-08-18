package br.com.desafio.multitenant.beneficiario.application;

public record BeneficiarioPessoaResult(
        Long id,
        String nome,
        String cpf
) {
}
