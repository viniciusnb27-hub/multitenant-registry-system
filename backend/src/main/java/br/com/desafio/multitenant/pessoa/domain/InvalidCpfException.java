package br.com.desafio.multitenant.pessoa.domain;

public class InvalidCpfException extends RuntimeException {

    public InvalidCpfException(String message) {
        super(message);
    }
}
