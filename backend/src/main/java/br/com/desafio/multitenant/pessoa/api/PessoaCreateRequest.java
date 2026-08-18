package br.com.desafio.multitenant.pessoa.api;

import br.com.desafio.multitenant.pessoa.application.PessoaCreateCommand;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

@Schema(description = "Dados para criação de uma Pessoa global")
public record PessoaCreateRequest(
        @NotBlank(message = "Nome é obrigatório")
        @Size(min = 2, max = 150, message = "Nome deve possuir entre 2 e 150 caracteres")
        @Schema(example = "João da Silva")
        String nome,

        @NotBlank(message = "CPF é obrigatório")
        @Size(max = 14, message = "CPF deve possuir no máximo 14 caracteres")
        @Schema(description = "CPF formatado ou com 11 dígitos", example = "123.456.789-09")
        String cpf,

        @PastOrPresent(message = "Data de nascimento não pode estar no futuro")
        @Schema(example = "1990-01-01")
        LocalDate dataNascimento,

        @Email(message = "Email inválido")
        @Size(max = 254, message = "Email deve possuir no máximo 254 caracteres")
        @Schema(example = "joao@example.com")
        String email
) {

    public PessoaCreateCommand toCommand() {
        return new PessoaCreateCommand(nome, cpf, dataNascimento, email);
    }
}
