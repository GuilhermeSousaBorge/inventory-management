package br.com.easyinventory.purchases;

import java.math.BigDecimal;

import br.com.easyinventory.catalog.CatalogRef;
import br.com.easyinventory.catalog.IngredientSummary;
import br.com.easyinventory.shared.domain.MeasureUnit;

/** Um item como sai na API, com a quantidade na medida do ingrediente. */
public record PurchaseItemResponse(CatalogRef ingredient, MeasureUnit measureUnit, BigDecimal quantity,
        long totalCents) {

    static PurchaseItemResponse from(PurchaseItem item, IngredientSummary ingredient) {
        return new PurchaseItemResponse(new CatalogRef(ingredient.id(), ingredient.name()), ingredient.measureUnit(),
                ingredient.fromBase(item.getQuantity()), item.getTotal().cents());
    }
}
