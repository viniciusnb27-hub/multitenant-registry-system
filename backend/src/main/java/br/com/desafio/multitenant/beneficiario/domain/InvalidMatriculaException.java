package br.com.desafio.multitenant.beneficiario.domain;

public class InvalidMatriculaException extends RuntimeException {

    public InvalidMatriculaException(String message) {
        super(message);
    }
}
