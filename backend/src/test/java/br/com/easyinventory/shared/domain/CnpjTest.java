package br.com.easyinventory.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import br.com.easyinventory.shared.error.InvalidDataException;

/** Validação do CNPJ numérico e do alfanumérico (Receita Federal, julho de 2026). */
class CnpjTest {

    @Test
    void aceitaCnpjNumericoComOuSemPontuacao() {
        assertThat(new Cnpj("11.222.333/0001-81").value()).isEqualTo("11222333000181");
        assertThat(new Cnpj("11222333000181").formatted()).isEqualTo("11.222.333/0001-81");
    }

    @Test
    void aceitaCnpjAlfanumericoEmMinusculas() {
        // exemplo publicado pela Receita Federal
        assertThat(new Cnpj("12.abc.345/01de-35").value()).isEqualTo("12ABC34501DE35");
    }

    @ParameterizedTest
    @ValueSource(strings = {"11.222.333/0001-82", "12ABC34501DE36", "00000000000000", "1122233300018",
            "11222333000181A", "12ABC34501DEX5", " "})
    void recusaInvalidos(String value) {
        assertThatThrownBy(() -> new Cnpj(value))
                .isInstanceOf(InvalidDataException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_CNPJ");
    }
}
