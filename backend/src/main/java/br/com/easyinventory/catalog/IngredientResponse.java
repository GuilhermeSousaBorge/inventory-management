package br.com.easyinventory.catalog;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

import br.com.easyinventory.shared.domain.MeasureUnit;

/**
 * Como um ingrediente sai na API, com categoria e fornecedor padrão resumidos (id e nome).
 *
 * @param defaultSupplier null quando não há fornecedor padrão
 */
public record IngredientResponse(UUID id, String name, @Schema(nullable = true) String description, CatalogRef category,
        MeasureUnit measureUnit, @Schema(nullable = true) CatalogRef defaultSupplier, boolean active) {

    static IngredientResponse from(Ingredient ingredient) {
        Category category = ingredient.getCategory();
        return new IngredientResponse(ingredient.getId(), ingredient.getName(), ingredient.getDescription(),
                new CatalogRef(category.getId(), category.getName()), ingredient.getMeasureUnit(),
                supplierRef(ingredient.getDefaultSupplier()), ingredient.isActive());
    }

    private static CatalogRef supplierRef(Supplier supplier) {
        if (supplier == null) {
            return null;
        }
        return new CatalogRef(supplier.getId(), supplier.getName());
    }
}
