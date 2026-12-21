package br.com.easyinventory.purchases;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

/** Custo médio ponderado: a divisão acontece uma vez só, no fim, com arredondamento ao centavo. */
class AverageCostTest {

    @Test
    void compraGrandePesaMais() {
        // 10 kg por R$ 300 e 1 kg por R$ 50: R$ 350 / 11000 g
        AverageCost cost = new AverageCost(35000, new BigDecimal("11000"));

        assertThat(cost.costOf(new BigDecimal("1000")).cents()).isEqualTo(3182);
        assertThat(cost.costOf(new BigDecimal("600")).cents()).isEqualTo(1909);
    }
}
