package br.com.desafio.multitenant.beneficiario.application;

import java.util.Map;

public class InvalidBeneficiarioDataException extends RuntimeException {

    private final Map<String, String> fieldErrors;

    public InvalidBeneficiarioDataException(Map<String, String> fieldErrors) {
        super("Dados do Beneficiário inválidos.");
        this.fieldErrors = Map.copyOf(fieldErrors);
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
