package br.com.desafio.multitenant.pessoa.application;

public class PessoaNotFoundException extends RuntimeException {

    public PessoaNotFoundException(Long id) {
        super("Pessoa não encontrada: " + id);
    }
}
