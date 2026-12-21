package br.com.easyinventory.stock;

import java.math.BigDecimal;
import java.util.UUID;

import br.com.easyinventory.shared.domain.MeasureUnit;

/**
 * Um saldo em alerta, como sai do banco (projeção, sem carregar entidades). O módulo
 * alerts transforma em resposta da API, com o nome da unidade e as quantidades na medida
 * do ingrediente.
 *
 * Quantidades na medida base (g, ml, un), como gravadas.
 *
 * @param minimumQuantity null quando a unidade não definiu mínimo (o alerta é só o negativo)
 */
public record StockAlertRow(UUID unitId, UUID ingredientId, String ingredientName, MeasureUnit measureUnit,
        BigDecimal quantity, BigDecimal minimumQuantity) {

    /** Negativo pesa mais: a contagem física já não bate com o sistema (ADR 013). */
    public boolean needsAdjustment() {
        return quantity.signum() < 0;
    }
}
