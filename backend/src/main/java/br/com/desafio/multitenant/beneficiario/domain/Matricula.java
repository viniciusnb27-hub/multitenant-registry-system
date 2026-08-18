package br.com.desafio.multitenant.beneficiario.domain;

import java.util.Locale;

public record Matricula(String value) {

    public static final int MAX_LENGTH = 64;

    public Matricula {
        if (value == null || value.isBlank()) {
            throw new InvalidMatriculaException("Matrícula é obrigatória");
        }
        if (value.length() > MAX_LENGTH || !value.equals(value.trim().toUpperCase(Locale.ROOT))) {
            throw new InvalidMatriculaException("Matrícula inválida");
        }
    }

    public static Matricula parse(String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            throw new InvalidMatriculaException("Matrícula é obrigatória");
        }

        String normalized = rawValue.trim().toUpperCase(Locale.ROOT);
        if (normalized.length() > MAX_LENGTH) {
            throw new InvalidMatriculaException(
                    "Matrícula deve possuir no máximo 64 caracteres");
        }
        return new Matricula(normalized);
    }

    public static String normalizeSearchTerm(String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            return null;
        }

        String normalized = rawValue.trim().toUpperCase(Locale.ROOT);
        if (normalized.length() > MAX_LENGTH) {
            throw new InvalidMatriculaException(
                    "Filtro de matrícula deve possuir no máximo 64 caracteres");
        }
        return normalized;
    }
}
