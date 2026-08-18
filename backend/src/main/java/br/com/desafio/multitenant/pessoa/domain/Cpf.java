package br.com.desafio.multitenant.pessoa.domain;

import java.util.regex.Pattern;

public record Cpf(String value) {

    private static final Pattern UNFORMATTED = Pattern.compile("\\d{11}");
    private static final Pattern FORMATTED = Pattern.compile("\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2}");
    private static final Pattern PARTIAL_SEARCH = Pattern.compile("[\\d.-]+");
    private static final Pattern REPEATED_DIGITS = Pattern.compile("(\\d)\\1{10}");

    public Cpf {
        if (value == null || !UNFORMATTED.matcher(value).matches() || !hasValidCheckDigits(value)) {
            throw invalidCpf();
        }
    }

    public static Cpf parse(String rawValue) {
        if (rawValue == null) {
            throw invalidCpf();
        }

        String candidate = rawValue.trim();
        if (!UNFORMATTED.matcher(candidate).matches()
                && !FORMATTED.matcher(candidate).matches()) {
            throw invalidCpf();
        }

        return new Cpf(candidate.replace(".", "").replace("-", ""));
    }

    public static String normalizeSearchTerm(String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            return null;
        }

        String candidate = rawValue.trim();
        if (!PARTIAL_SEARCH.matcher(candidate).matches()) {
            throw new InvalidCpfException("Filtro de CPF inválido");
        }

        String digits = candidate.replace(".", "").replace("-", "");
        if (digits.isEmpty() || digits.length() > 11) {
            throw new InvalidCpfException("Filtro de CPF inválido");
        }
        return digits;
    }

    private static boolean hasValidCheckDigits(String digits) {
        if (REPEATED_DIGITS.matcher(digits).matches()) {
            return false;
        }

        int firstCheckDigit = calculateCheckDigit(digits, 9, 10);
        int secondCheckDigit = calculateCheckDigit(digits, 10, 11);
        return Character.digit(digits.charAt(9), 10) == firstCheckDigit
                && Character.digit(digits.charAt(10), 10) == secondCheckDigit;
    }

    private static int calculateCheckDigit(String digits, int length, int initialWeight) {
        int sum = 0;
        for (int index = 0; index < length; index++) {
            sum += Character.digit(digits.charAt(index), 10) * (initialWeight - index);
        }
        int remainder = sum % 11;
        return remainder < 2 ? 0 : 11 - remainder;
    }

    private static InvalidCpfException invalidCpf() {
        return new InvalidCpfException("CPF inválido");
    }
}
