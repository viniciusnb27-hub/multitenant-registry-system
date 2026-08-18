package br.com.desafio.multitenant.pessoa.application;

public class StaleResourceException extends RuntimeException {

    public StaleResourceException() {
        super("O recurso foi alterado por outra requisição.");
    }
}
