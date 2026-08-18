package br.com.desafio.multitenant.pessoa.application;

public class CpfAlreadyExistsException extends RuntimeException {

    public CpfAlreadyExistsException() {
        super("Já existe uma Pessoa cadastrada com este CPF.");
    }
}
