package br.com.easyinventory.menu;

import java.util.UUID;

import br.com.easyinventory.shared.api.QuantityRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * Uma linha da ficha técnica no corpo do produto: ingrediente e quantidade, em qualquer
 * medida da mesma grandeza do ingrediente ("250 g" de uma mussarela controlada em kg).
 */
public record RecipeItemRequest(@NotNull UUID ingredientId, @NotNull @Valid QuantityRequest quantity) {
}
