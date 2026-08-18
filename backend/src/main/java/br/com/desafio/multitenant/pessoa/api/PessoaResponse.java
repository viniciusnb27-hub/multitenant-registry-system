package br.com.desafio.multitenant.pessoa.api;

import br.com.desafio.multitenant.pessoa.application.PessoaResult;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.time.OffsetDateTime;

@Schema(description = "Pessoa global cadastrada")
public record PessoaResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "João da Silva") String nome,
        @Schema(description = "CPF normalizado com 11 dígitos", example = "12345678909") String cpf,
        @Schema(example = "1990-01-01") LocalDate dataNascimento,
        @Schema(example = "joao@example.com") String email,
        @Schema(description = "Versão para concorrência otimista", example = "0") Long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {

    public static PessoaResponse from(PessoaResult pessoa) {
        return new PessoaResponse(
                pessoa.id(),
                pessoa.nome(),
                pessoa.cpf(),
                pessoa.dataNascimento(),
                pessoa.email(),
                pessoa.version(),
                pessoa.createdAt(),
                pessoa.updatedAt()
        );
    }
}
