package br.com.easyinventory.menu;

import java.math.BigDecimal;

import br.com.easyinventory.catalog.CatalogRef;
import br.com.easyinventory.catalog.IngredientSummary;
import br.com.easyinventory.shared.domain.MeasureUnit;

/** Uma linha da ficha como sai na API, com a quantidade na medida do ingrediente. */
public record RecipeItemResponse(CatalogRef ingredient, MeasureUnit measureUnit, BigDecimal quantity,
        boolean ingredientActive) {

    static RecipeItemResponse from(RecipeItem item, IngredientSummary ingredient) {
        return new RecipeItemResponse(new CatalogRef(ingredient.id(), ingredient.name()), ingredient.measureUnit(),
                ingredient.fromBase(item.getQuantity()), ingredient.active());
    }
}
