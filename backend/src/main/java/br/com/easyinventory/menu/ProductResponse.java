package br.com.easyinventory.menu;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import br.com.easyinventory.catalog.IngredientSummary;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Um produto como sai na API, só com as variações ativas (as que estão no cardápio),
 * da mais barata para a mais cara: P, M, G.
 */
public record ProductResponse(UUID id, String name, @Schema(nullable = true) String description, boolean active,
        List<VariantResponse> variants) {

    static ProductResponse from(Product product, Map<UUID, IngredientSummary> ingredients) {
        List<VariantResponse> variants = product.getActiveVariants().stream()
                .sorted(Comparator.comparing((ProductVariant variant) -> variant.getPrice().cents())
                        .thenComparing(ProductVariant::getName))
                .map(variant -> VariantResponse.from(variant, ingredients))
                .toList();
        return new ProductResponse(product.getId(), product.getName(), product.getDescription(), product.isActive(),
                variants);
    }
}
