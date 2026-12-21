package br.com.easyinventory.catalog;

import java.util.UUID;

import br.com.easyinventory.shared.domain.MeasureUnit;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Corpo de POST /api/ingredients e PUT /api/ingredients/{id}. */
public record IngredientRequest(
        @NotBlank @Size(max = Ingredient.NAME_MAX_LENGTH) String name,
        @Size(max = Ingredient.DESCRIPTION_MAX_LENGTH) String description,
        @NotNull UUID categoryId,
        @NotNull MeasureUnit measureUnit,
        UUID defaultSupplierId) {
}
