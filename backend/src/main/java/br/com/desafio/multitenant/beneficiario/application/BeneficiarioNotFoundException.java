package br.com.desafio.multitenant.beneficiario.application;

public class BeneficiarioNotFoundException extends RuntimeException {

    public BeneficiarioNotFoundException(Long id) {
        super("Beneficiário não encontrado para o ID " + id + ".");
    }
}
