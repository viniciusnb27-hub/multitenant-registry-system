package br.com.desafio.multitenant.beneficiario.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MatriculaTest {

    @Test
    void trimsAndNormalizesWithLocaleIndependentUppercase() {
        assertThat(Matricula.parse("  abc-iı-123  ").value()).isEqualTo("ABC-II-123");
    }

    @Test
    void acceptsExactlySixtyFourCharactersAfterNormalization() {
        String value = "a".repeat(Matricula.MAX_LENGTH);

        assertThat(Matricula.parse(value).value()).isEqualTo("A".repeat(64));
    }

    @Test
    void appliesLengthLimitAfterTrimmingExternalWhitespace() {
        String value = "  " + "a".repeat(Matricula.MAX_LENGTH) + "  ";

        assertThat(Matricula.parse(value).value()).isEqualTo("A".repeat(64));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   \t "})
    void rejectsMissingEnrollment(String value) {
        assertThatThrownBy(() -> Matricula.parse(value))
                .isInstanceOf(InvalidMatriculaException.class)
                .hasMessage("Matrícula é obrigatória");
    }

    @Test
    void rejectsValueLongerThanDatabaseColumnAfterNormalization() {
        assertThatThrownBy(() -> Matricula.parse("a".repeat(65)))
                .isInstanceOf(InvalidMatriculaException.class)
                .hasMessageContaining("64");
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc-123", " ABC-123", "ABC-123 "})
    void canonicalConstructorRejectsNonNormalizedValue(String value) {
        assertThatThrownBy(() -> new Matricula(value))
                .isInstanceOf(InvalidMatriculaException.class);
    }

    @Test
    void canonicalConstructorKeepsNormalizedInvariant() {
        assertThat(new Matricula("ABC-123").value()).isEqualTo("ABC-123");
    }

    @Test
    void ignoresBlankSearchAndNormalizesPartialLiteralTerm() {
        assertThat(Matricula.normalizeSearchTerm("   ")).isNull();
        assertThat(Matricula.normalizeSearchTerm("  %_abc-1  ")).isEqualTo("%_ABC-1");
    }

    @Test
    void rejectsSearchTermLongerThanDatabaseColumn() {
        assertThatThrownBy(() -> Matricula.normalizeSearchTerm("x".repeat(65)))
                .isInstanceOf(InvalidMatriculaException.class)
                .hasMessageContaining("64");
    }
}
