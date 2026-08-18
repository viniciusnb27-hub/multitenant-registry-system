package br.com.desafio.multitenant.beneficiario.api;

import br.com.desafio.multitenant.beneficiario.application.BeneficiarioPessoaResult;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resumo da Pessoa global vinculada ao Beneficiário")
public record BeneficiarioPessoaResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "João da Silva") String nome,
        @Schema(description = "CPF normalizado com 11 dígitos", example = "12345678909") String cpf
) {

    public static BeneficiarioPessoaResponse from(BeneficiarioPessoaResult pessoa) {
        return new BeneficiarioPessoaResponse(
                pessoa.id(), pessoa.nome(), pessoa.cpf());
    }
}
