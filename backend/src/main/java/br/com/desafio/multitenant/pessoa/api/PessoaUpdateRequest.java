package br.com.desafio.multitenant.pessoa.api;

import br.com.desafio.multitenant.pessoa.application.PessoaUpdateCommand;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

@Schema(description = "Dados mutáveis da Pessoa e sua versão para concorrência otimista")
public record PessoaUpdateRequest(
        @NotBlank(message = "Nome é obrigatório")
        @Size(min = 2, max = 150, message = "Nome deve possuir entre 2 e 150 caracteres")
        @Schema(example = "João da Silva Atualizado")
        String nome,

        @NotBlank(message = "CPF é obrigatório")
        @Size(max = 14, message = "CPF deve possuir no máximo 14 caracteres")
        @Schema(description = "CPF formatado ou com 11 dígitos", example = "12345678909")
        String cpf,

        @PastOrPresent(message = "Data de nascimento não pode estar no futuro")
        @Schema(example = "1990-01-01")
        LocalDate dataNascimento,

        @Email(message = "Email inválido")
        @Size(max = 254, message = "Email deve possuir no máximo 254 caracteres")
        @Schema(example = "joao.atualizado@example.com")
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
