package br.com.desafio.multitenant.pessoa.application;

public record PessoaSearchCriteria(
        int page,
        int size,
        String nome,
        String cpf,
        String sort
) {
}
