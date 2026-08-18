package br.com.desafio.multitenant.pessoa.application;

import java.time.LocalDate;

public record PessoaUpdateCommand(
        String nome,
        String cpf,
        LocalDate dataNascimento,
        String email,
        Long version
) {
}
