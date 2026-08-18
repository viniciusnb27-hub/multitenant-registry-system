package br.com.desafio.multitenant.pessoa.api;

import br.com.desafio.multitenant.pessoa.application.PessoaUpdateCommand;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.LocalDate;

@Schema(description = "Dados mutáveis da Pessoa e sua versão para concorrência otimista")
public record PessoaUpdateRequest(
        @NotBlank(message = "Nome é obrigatório")
        @Schema(
                description = "Nome entre 2 e 150 caracteres após trim",
                example = "João da Silva Atualizado",
                minLength = 2,
                maxLength = 150)
        String nome,

        @NotBlank(message = "CPF é obrigatório")
        @Schema(
                description = "CPF formatado ou com 11 dígitos; espaços externos são ignorados",
                example = "12345678909",
                minLength = 11,
                maxLength = 14)
        String cpf,

        @PastOrPresent(message = "Data de nascimento não pode estar no futuro")
        @Schema(example = "1990-01-01")
        LocalDate dataNascimento,

        @Schema(
                description = "Email opcional com até 254 caracteres após trim",
                example = "joao.atualizado@example.com",
                maxLength = 254)
        String email,

        @NotNull(message = "Versão é obrigatória")
        @PositiveOrZero(message = "Versão não pode ser negativa")
        @Schema(description = "Versão retornada pela leitura anterior", example = "0")
        Long version
) {

    public PessoaUpdateCommand toCommand() {
        return new PessoaUpdateCommand(nome, cpf, dataNascimento, email, version);
    }
}
