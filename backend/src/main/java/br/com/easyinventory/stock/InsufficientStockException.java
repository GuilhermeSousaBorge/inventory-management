package br.com.easyinventory.stock;

import java.math.BigDecimal;

import br.com.easyinventory.shared.error.BusinessRuleException;

/**
 * Uma saída pediu mais do que o saldo (422 INSUFFICIENT_STOCK).
 *
 * Guarda os números na medida base porque é o que o StockBalance conhece. O
 * StockService, que sabe a medida do ingrediente, troca a mensagem por uma que a
 * pessoa entende ("há 12 kg", e não "há 12000").
 */
class InsufficientStockException extends BusinessRuleException {

    private final BigDecimal available;
    private final BigDecimal requested;

    InsufficientStockException(BigDecimal available, BigDecimal requested) {
        super("Saldo insuficiente", "INSUFFICIENT_STOCK");
        this.available = available;
        this.requested = requested;
    }

    BigDecimal available() {
        return available;
    }

    BigDecimal requested() {
        return requested;
    }
}
