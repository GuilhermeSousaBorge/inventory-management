package br.com.easyinventory.stock;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** A direção de cada tipo: compra só entra, perda só sai, ajuste vai dos dois jeitos, estorno só entra, zero nunca. */
class MovementTypeTest {

    @Test
    void direcaoDeCadaTipo() {
        assertThat(MovementType.PURCHASE.accepts(1)).isTrue();
        assertThat(MovementType.PURCHASE.accepts(-1)).isFalse();
        assertThat(MovementType.WASTE.accepts(-1)).isTrue();
        assertThat(MovementType.WASTE.accepts(1)).isFalse();
        assertThat(MovementType.ADJUSTMENT.accepts(1)).isTrue();
        assertThat(MovementType.ADJUSTMENT.accepts(-1)).isTrue();
        assertThat(MovementType.ADJUSTMENT.accepts(0)).isFalse();
        assertThat(MovementType.TRANSFER_IN.accepts(1)).isTrue();
        assertThat(MovementType.TRANSFER_OUT.accepts(-1)).isTrue();
        assertThat(MovementType.ORDER_CONSUMPTION.accepts(-1)).isTrue();
        assertThat(MovementType.ORDER_REVERSAL.accepts(1)).isTrue();
        assertThat(MovementType.ORDER_REVERSAL.accepts(-1)).isFalse();
    }

    @Test
    void soDesperdicioEDescarteSaoPerdas() {
        assertThat(MovementType.WASTE.isLoss()).isTrue();
        assertThat(MovementType.SPOILAGE.isLoss()).isTrue();
        assertThat(MovementType.ADJUSTMENT.isLoss()).isFalse();
        assertThat(MovementType.ORDER_CONSUMPTION.isLoss()).isFalse();
    }
}
