package br.com.desafio.multitenant.pessoa.application;

public class PessoaInUseException extends RuntimeException {

    public PessoaInUseException(Long id) {
        super("Pessoa está vinculada a um ou mais beneficiários: " + id);
    }
}
