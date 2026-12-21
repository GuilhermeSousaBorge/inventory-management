package br.com.easyinventory.menu;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import br.com.easyinventory.catalog.IngredientSummary;

/** Uma variação como sai na API: nome, preço em centavos e ficha técnica. */
public record VariantResponse(UUID id, String name, long priceCents, List<RecipeItemResponse> recipe) {

    static VariantResponse from(ProductVariant variant, Map<UUID, IngredientSummary> ingredients) {
        List<RecipeItemResponse> recipe = variant.getRecipe().stream()
                .map(item -> RecipeItemResponse.from(item, ingredients.get(item.getIngredientId())))
                // ordem alfabética, para a tela não mudar a cada requisição
                .sorted(Comparator.comparing(item -> item.ingredient().name()))
                .toList();
        return new VariantResponse(variant.getId(), variant.getName(), variant.getPrice().cents(), recipe);
    }
}
