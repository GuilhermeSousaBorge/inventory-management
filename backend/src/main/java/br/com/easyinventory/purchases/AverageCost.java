package br.com.easyinventory.purchases;

import java.math.BigDecimal;
import java.math.RoundingMode;

import br.com.easyinventory.shared.domain.Money;

/**
 * Custo médio ponderado de um ingrediente: tudo o que se pagou por ele dividido por tudo
 * o que se comprou, nas compras recebidas (decisão da F4).
 *
 * "Ponderado" quer dizer que compra grande pesa mais: 10 kg a R$ 30 e 1 kg a R$ 50 dão
 * (300 + 50) / 11 = R$ 31,82 o quilo, e não a média simples (30 + 50) / 2 = R$ 40.
 *
 * Guarda os dois totais, e não o preço unitário já dividido, para a divisão acontecer uma
 * vez só, no fim (costOf): dividir antes e multiplicar depois acumularia arredondamento.
 *
 * @param totalCents   soma do que se pagou, em centavos
 * @param baseQuantity soma do que se comprou, na medida base (g, ml, un); sempre > 0
 */
public record AverageCost(long totalCents, BigDecimal baseQuantity) {

    /** Custo de uma quantidade (na medida base) por este preço médio, arredondado ao centavo. */
    public Money costOf(BigDecimal baseAmount) {
        BigDecimal cents = BigDecimal.valueOf(totalCents).multiply(baseAmount)
                .divide(baseQuantity, 0, RoundingMode.HALF_UP);
        return Money.ofCents(cents.longValueExact());
    }
}
