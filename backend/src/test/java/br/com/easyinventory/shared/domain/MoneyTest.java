package br.com.easyinventory.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import br.com.easyinventory.shared.error.InvalidDataException;

/** Money: centavos, nunca negativo, soma e multiplicação sem estourar em silêncio. */
class MoneyTest {

    @Test
    void somaEmCentavos() {
        assertThat(Money.ofCents(1290).plus(Money.ofCents(10))).isEqualTo(Money.ofCents(1300));
    }

    @Test
    void multiplicaPelaQuantidade() {
        assertThat(Money.ofCents(5490).times(3)).isEqualTo(Money.ofCents(16470));
    }

    @Test
    void recusaNegativo() {
        assertThatThrownBy(() -> Money.ofCents(-1)).isInstanceOf(InvalidDataException.class);
    }

    @Test
    void estouroViraErroEmVezDeNumeroNegativo() {
        assertThatThrownBy(() -> Money.ofCents(Long.MAX_VALUE).plus(Money.ofCents(1)))
                .isInstanceOf(ArithmeticException.class);
    }
}
