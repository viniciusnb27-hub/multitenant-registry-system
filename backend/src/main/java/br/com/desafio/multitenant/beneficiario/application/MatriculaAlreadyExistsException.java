package br.com.desafio.multitenant.beneficiario.application;

public class MatriculaAlreadyExistsException extends RuntimeException {

    public MatriculaAlreadyExistsException() {
        super("A matrícula já está cadastrada no tenant selecionado.");
    }
}
