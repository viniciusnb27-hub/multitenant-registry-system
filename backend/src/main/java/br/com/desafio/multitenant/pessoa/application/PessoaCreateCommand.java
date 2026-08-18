package br.com.desafio.multitenant.pessoa.application;

import java.time.LocalDate;

public record PessoaCreateCommand(
        String nome,
        String cpf,
        LocalDate dataNascimento,
        String email
) {
}
