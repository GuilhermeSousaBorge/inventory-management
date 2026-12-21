package br.com.easyinventory.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import br.com.easyinventory.shared.error.InvalidDataException;

/** Tabela de conversão (MeasureUnit) e contas com Quantity. */
class QuantityTest {

    @Test
    void cadaGrandezaTemSuaMedidaBase() {
        assertThat(MeasureUnit.KG.base()).isEqualTo(MeasureUnit.G);
        assertThat(MeasureUnit.L.base()).isEqualTo(MeasureUnit.ML);
        assertThat(MeasureUnit.UN.base()).isEqualTo(MeasureUnit.UN);
    }

    @Test
    void converteParaABase() {
        assertThat(Quantity.of("1.5", MeasureUnit.KG).toBase()).isEqualTo(Quantity.of("1500", MeasureUnit.G));
        assertThat(Quantity.of("0.25", MeasureUnit.L).toBase()).isEqualTo(Quantity.of("250", MeasureUnit.ML));
    }

    @Test
    void converteDaBaseParaAMedidaMaior() {
        assertThat(Quantity.of("200", MeasureUnit.G).convertTo(MeasureUnit.KG))
                .isEqualTo(Quantity.of("0.2", MeasureUnit.KG));
    }

    @Test
    void guardaSempreTresCasasComArredondamentoHalfUp() {
        assertThat(Quantity.of("1.0005", MeasureUnit.KG).amount()).isEqualByComparingTo("1.001");
        assertThat(Quantity.of("1", MeasureUnit.KG).amount().scale()).isEqualTo(3);
        // 1 g em kg = 0,001; 0,4 g some porque fica abaixo da precisão
        assertThat(Quantity.of("0.4", MeasureUnit.G).convertTo(MeasureUnit.KG).amount())
                .isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void somaESubtraiConvertendoParaAMedidaDaEsquerda() {
        Quantity total = Quantity.of("1", MeasureUnit.KG).plus(Quantity.of("200", MeasureUnit.G));
        assertThat(total).isEqualTo(Quantity.of("1.2", MeasureUnit.KG));

        Quantity rest = Quantity.of("1", MeasureUnit.L).minus(Quantity.of("1200", MeasureUnit.ML));
        assertThat(rest.isNegative()).isTrue();
    }

    @Test
    void comparaPeloValorReal() {
        assertThat(Quantity.of("1", MeasureUnit.KG).isSameAmountAs(Quantity.of("1000", MeasureUnit.G))).isTrue();
        assertThat(Quantity.of("999", MeasureUnit.G).isLessThan(Quantity.of("1", MeasureUnit.KG))).isTrue();
    }

    @Test
    void recusaGrandezasDiferentes() {
        assertThatThrownBy(() -> Quantity.of("1", MeasureUnit.KG).convertTo(MeasureUnit.L))
                .isInstanceOf(InvalidDataException.class)
                .hasFieldOrPropertyWithValue("code", "INCOMPATIBLE_UNITS");
        assertThatThrownBy(() -> Quantity.of("1", MeasureUnit.UN).plus(Quantity.of("1", MeasureUnit.G)))
                .isInstanceOf(InvalidDataException.class);
    }

    @Test
    void recusaVazios() {
        assertThatThrownBy(() -> new Quantity(null, MeasureUnit.G)).isInstanceOf(InvalidDataException.class);
        assertThatThrownBy(() -> new Quantity(BigDecimal.ONE, null)).isInstanceOf(InvalidDataException.class);
    }

    @Test
    void textoLegivel() {
        assertThat(Quantity.of("1.500", MeasureUnit.KG)).hasToString("1.5 kg");
    }
}
