package br.com.easyinventory.stock;

import java.math.BigDecimal;

import br.com.easyinventory.catalog.CatalogRef;
import br.com.easyinventory.shared.domain.MeasureUnit;
import br.com.easyinventory.shared.domain.Quantity;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Uma linha da tela de estoque: o ingrediente, quanto há na unidade e o mínimo.
 *
 * As quantidades saem na medida do ingrediente (measureUnit), já convertidas da base:
 * o banco tem 25000 g, a tela recebe 25 e "KG".
 *
 * @param minimumQuantity  null quando a unidade não definiu mínimo
 * @param ingredientActive false para ingrediente desativado que ainda tem saldo
 * @param needsAdjustment  saldo negativo: os pedidos consumiram mais do que o sistema
 *                         tinha, então a contagem física está diferente (ADR 013)
 */
public record StockItemResponse(CatalogRef ingredient, CatalogRef category, MeasureUnit measureUnit,
        BigDecimal quantity, @Schema(nullable = true) BigDecimal minimumQuantity, boolean belowMinimum,
        boolean ingredientActive, boolean needsAdjustment) {

    static StockItemResponse from(StockRow row) {
        BigDecimal quantity = row.quantity() == null ? BigDecimal.ZERO : row.quantity();
        // abaixo é estritamente menor: com mínimo 5 kg e saldo 5 kg, ainda não falta
        boolean below = row.minimumQuantity() != null && quantity.compareTo(row.minimumQuantity()) < 0;
        return new StockItemResponse(new CatalogRef(row.ingredientId(), row.ingredientName()),
                new CatalogRef(row.categoryId(), row.categoryName()), row.measureUnit(),
                fromBase(quantity, row.measureUnit()), minimum(row), below, row.ingredientActive(),
                quantity.signum() < 0);
    }

    private static BigDecimal minimum(StockRow row) {
        if (row.minimumQuantity() == null) {
            return null;
        }
        return fromBase(row.minimumQuantity(), row.measureUnit());
    }

    private static BigDecimal fromBase(BigDecimal baseAmount, MeasureUnit unit) {
        return new Quantity(baseAmount, unit.base()).convertTo(unit).amount();
    }
}
