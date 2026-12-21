package br.com.easyinventory.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import br.com.easyinventory.shared.error.InvalidDataException;

/**
 * Validação e normalização do tipo Email.
 */
class EmailTest {

    @Test
    void normalizaParaMinusculoSemEspacos() {
        assertThat(new Email("  Ana@Pizzaria.COM ").value()).isEqualTo("ana@pizzaria.com");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "ana", "ana@", "@pizzaria.com", "ana@pizzaria", "ana pizzaria@x.com"})
    void recusaEmailInvalido(String value) {
        assertThatThrownBy(() -> new Email(value))
                .isInstanceOf(InvalidDataException.class)
                .extracting("code").isEqualTo("INVALID_EMAIL");
    }

    @Test
    void recusaMaisDe254Caracteres() {
        String longo = "a".repeat(250) + "@x.com";
        assertThatThrownBy(() -> new Email(longo)).isInstanceOf(InvalidDataException.class);
    }

    @Test
    void doisEmailsComMesmoValorSaoIguais() {
        assertThat(new Email("ANA@x.com")).isEqualTo(new Email("ana@x.com"));
    }
}
