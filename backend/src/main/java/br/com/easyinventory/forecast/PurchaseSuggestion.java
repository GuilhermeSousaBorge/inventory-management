package br.com.easyinventory.forecast;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * A conta da previsão de compras para um ingrediente, sem banco e sem Spring, para ser
 * fácil de ler e de testar (decisões da F5, ADR 015):
 *
 *   sugestão = média diária × dias a cobrir + mínimo − saldo − compras pendentes
 *
 * Todas as quantidades estão na medida base (g, ml, un).
 *
 * @param used        quanto foi usado nos dias de histórico (historyDays)
 * @param historyDays dias completos de histórico, no máximo HISTORY_DAYS
 * @param balance     saldo atual; pode ser negativo (ADR 013)
 * @param minimum     estoque mínimo; zero quando a unidade não definiu
 * @param pending     quantidade em compras pendentes
 */
record PurchaseSuggestion(BigDecimal used, int historyDays, BigDecimal balance, BigDecimal minimum,
        BigDecimal pending) {

    /** 4 semanas completas: cada dia da semana aparece 4 vezes, então o fim de semana pesa certo. */
    static final int HISTORY_DAYS = 28;

    /** Com menos de uma semana, um sábado cheio viraria "todo dia é sábado". */
    static final int MIN_HISTORY_DAYS = 7;

    boolean hasEnoughHistory() {
        return historyDays >= MIN_HISTORY_DAYS;
    }

    /** Só para mostrar na tela; quantityFor não usa este valor já arredondado. */
    BigDecimal dailyAverage() {
        return usedOrZero().divide(BigDecimal.valueOf(historyDays), 3, RoundingMode.HALF_UP);
    }

    /**
     * Quanto comprar para cobrir os próximos dias. Zero quando já há o bastante.
     *
     * A divisão fica por último e arredonda para cima, até 1 g, 1 ml ou 1 un inteiro:
     * não existe meia caixa de pizza, e faltar é pior que sobrar um grama.
     */
    BigDecimal quantityFor(int days) {
        BigDecimal expectedUse = usedOrZero().multiply(BigDecimal.valueOf(days))
                .divide(BigDecimal.valueOf(historyDays), 6, RoundingMode.CEILING);
        // saldo negativo conta como zero: a prateleira não tem "menos 2 kg", e sim um
        // erro de contagem. Somar esse erro à compra faria comprar demais
        BigDecimal available = balance.max(BigDecimal.ZERO).add(pending);
        return expectedUse.add(minimum).subtract(available).max(BigDecimal.ZERO).setScale(0, RoundingMode.CEILING);
    }

    /** Estorno de um pedido de antes do período pode passar das baixas; uso nunca é negativo. */
    private BigDecimal usedOrZero() {
        return used.max(BigDecimal.ZERO);
    }
}
