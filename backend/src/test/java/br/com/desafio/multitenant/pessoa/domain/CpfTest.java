package br.com.desafio.multitenant.pessoa.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CpfTest {

    @ParameterizedTest
    @ValueSource(strings = {"52998224725", "12345678909", "10000000108"})
    void acceptsValidUnformattedCpf(String value) {
        assertThat(Cpf.parse(value).value()).isEqualTo(value);
    }

    @Test
    void acceptsCanonicalMaskAndTrimsOuterWhitespace() {
        assertThat(Cpf.parse(" 529.982.247-25 ").value()).isEqualTo("52998224725");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "52998224724",
            "11111111111",
            "00000000000",
            "529.982247-25",
            "529 982 247 25",
            "abc52998224725",
            "5299822472"
    })
    void rejectsInvalidCpf(String value) {
        assertThatThrownBy(() -> Cpf.parse(value))
                .isInstanceOf(InvalidCpfException.class)
                .hasMessage("CPF inválido");
    }

    @Test
    void rejectsNullCpf() {
        assertThatThrownBy(() -> Cpf.parse(null))
                .isInstanceOf(InvalidCpfException.class);
    }

    @Test
    void normalizesPartialCpfFilterWithoutValidatingCheckDigits() {
        assertThat(Cpf.normalizeSearchTerm(" 529.982-2 ")).isEqualTo("5299822");
    }

    @Test
    void ignoresBlankCpfFilter() {
        assertThat(Cpf.normalizeSearchTerm("  ")).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"529A982", "............", "123456789012"})
    void rejectsInvalidPartialCpfFilter(String value) {
        assertThatThrownBy(() -> Cpf.normalizeSearchTerm(value))
                .isInstanceOf(InvalidCpfException.class)
                .hasMessage("Filtro de CPF inválido");
    }
}
