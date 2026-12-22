package br.com.easyinventory.forecast;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

/** A conta da previsão de compras, sem banco. Quantidades em gramas. */
class PurchaseSuggestionTest {

    @Test
    void exemploDaDecisao() {
        // 4 kg/dia por 7 dias + mínimo 5 kg - saldo 10 kg - 8 kg a caminho = 15 kg
        PurchaseSuggestion suggestion = suggestion("112000", 28, "10000", "5000", "8000");
        assertThat(suggestion.dailyAverage()).isEqualByComparingTo("4000");
        assertThat(suggestion.quantityFor(7)).isEqualByComparingTo("15000");
    }

    @Test
    void nuncaSugereQuantidadeNegativa() {
        assertThat(suggestion("2800", 28, "10000", "0", "0").quantityFor(7)).isEqualByComparingTo("0");
    }

    @Test
    void saldoNegativoContaComoZero() {
        // 100 g/dia por 7 dias; os -500 g não entram na compra
        assertThat(suggestion("2800", 28, "-500", "0", "0").quantityFor(7)).isEqualByComparingTo("700");
    }

    @Test
    void divideSoPelosDiasQueTemHistorico() {
        // 1000 g em 10 dias são 100 por dia, e não 1000 / 28
        assertThat(suggestion("1000", 10, "0", "0", "0").quantityFor(7)).isEqualByComparingTo("700");
    }

    @Test
    void arredondaParaCimaAteAMedidaInteira() {
        // 10 caixas em 28 dias = 2,5 caixas em 7 dias -> 3
        assertThat(suggestion("10", 28, "0", "0", "0").quantityFor(7)).isEqualByComparingTo("3");
        // divisão exata não ganha uma unidade a mais: 28 em 28 dias = 7 em 7 dias
        assertThat(suggestion("28", 28, "0", "0", "0").quantityFor(7)).isEqualByComparingTo("7");
    }

    @Test
    void estornoMaiorQueOUsoContaComoZero() {
        PurchaseSuggestion suggestion = suggestion("-300", 28, "0", "200", "0");
        assertThat(suggestion.dailyAverage()).isEqualByComparingTo("0");
        assertThat(suggestion.quantityFor(7)).isEqualByComparingTo("200");
    }

    @Test
    void precisaDeUmaSemanaDeHistorico() {
        assertThat(suggestion("100", 6, "0", "0", "0").hasEnoughHistory()).isFalse();
        assertThat(suggestion("100", 7, "0", "0", "0").hasEnoughHistory()).isTrue();
    }

    private static PurchaseSuggestion suggestion(String used, int days, String balance, String minimum,
            String pending) {
        return new PurchaseSuggestion(new BigDecimal(used), days, new BigDecimal(balance), new BigDecimal(minimum),
                new BigDecimal(pending));
    }
}
