package br.com.desafio.multitenant.pessoa.application;

import java.util.LinkedHashMap;
import java.util.Map;

public class InvalidPessoaDataException extends RuntimeException {

    private final Map<String, String> fieldErrors;

    public InvalidPessoaDataException(Map<String, String> fieldErrors) {
        super("A requisição contém campos inválidos.");
        this.fieldErrors = Map.copyOf(new LinkedHashMap<>(fieldErrors));
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
