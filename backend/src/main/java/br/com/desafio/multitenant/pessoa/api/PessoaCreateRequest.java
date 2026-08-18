package br.com.desafio.multitenant.pessoa.api;

import br.com.desafio.multitenant.pessoa.application.PessoaCreateCommand;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;

import java.time.LocalDate;

@Schema(description = "Dados para criação de uma Pessoa global")
public record PessoaCreateRequest(
        @NotBlank(message = "Nome é obrigatório")
        @Schema(
                description = "Nome entre 2 e 150 caracteres após trim",
                example = "João da Silva",
                minLength = 2,
                maxLength = 150)
        String nome,

        @NotBlank(message = "CPF é obrigatório")
        @Schema(
                description = "CPF formatado ou com 11 dígitos; espaços externos são ignorados",
                example = "123.456.789-09",
                minLength = 11,
                maxLength = 14)
        String cpf,

        @PastOrPresent(message = "Data de nascimento não pode estar no futuro")
        @Schema(example = "1990-01-01")
        LocalDate dataNascimento,

        @Schema(
                description = "Email opcional com até 254 caracteres após trim",
                example = "joao@example.com",
                maxLength = 254)
        String email
) {

    public PessoaCreateCommand toCommand() {
        return new PessoaCreateCommand(nome, cpf, dataNascimento, email);
    }
}
