package br.com.easyinventory.alerts;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import br.com.easyinventory.catalog.CatalogRef;
import br.com.easyinventory.shared.domain.MeasureUnit;
import br.com.easyinventory.shared.domain.Quantity;
import br.com.easyinventory.stock.StockAlertRow;
import br.com.easyinventory.units.UnitSummary;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Um ingrediente em alerta numa unidade, como sai na API. As quantidades saem na medida
 * do ingrediente, como na tela de estoque.
 *
 * @param minimumQuantity null quando a unidade não definiu mínimo (alerta só por negativo)
 */
public record StockAlertResponse(UnitSummary unit, CatalogRef ingredient, MeasureUnit measureUnit,
        BigDecimal quantity, @Schema(nullable = true) BigDecimal minimumQuantity, StockAlertKind kind) {

    static StockAlertResponse from(StockAlertRow row, Map<UUID, UnitSummary> units) {
        StockAlertKind kind = row.needsAdjustment() ? StockAlertKind.NEEDS_ADJUSTMENT : StockAlertKind.BELOW_MINIMUM;
        return new StockAlertResponse(units.get(row.unitId()), new CatalogRef(row.ingredientId(),
                row.ingredientName()), row.measureUnit(), fromBase(row.quantity(), row.measureUnit()),
                minimum(row), kind);
    }

    private static BigDecimal minimum(StockAlertRow row) {
        if (row.minimumQuantity() == null) {
            return null;
        }
        return fromBase(row.minimumQuantity(), row.measureUnit());
    }

    private static BigDecimal fromBase(BigDecimal baseAmount, MeasureUnit unit) {
        return new Quantity(baseAmount, unit.base()).convertTo(unit).amount();
    }
}
