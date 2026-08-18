package br.com.desafio.multitenant.pessoa.application;

import java.time.LocalDate;
import java.time.OffsetDateTime;

public record PessoaResult(
        Long id,
        String nome,
        String cpf,
        LocalDate dataNascimento,
        String email,
        Long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
