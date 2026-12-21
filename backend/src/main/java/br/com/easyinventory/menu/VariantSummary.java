package br.com.easyinventory.menu;

import java.util.List;
import java.util.UUID;

import br.com.easyinventory.menu.Product.RecipeLine;
import br.com.easyinventory.shared.domain.Money;

/**
 * O que o módulo orders precisa saber de uma variação, sem receber a entidade (mesma
 * ideia do IngredientSummary): nomes para a tela, preço para o pedido e a ficha para a
 * baixa.
 *
 * @param forSale produto e variação ativos: só assim a variação entra num pedido novo
 * @param recipe  a ficha técnica atual, com quantidades na medida base
 */
public record VariantSummary(UUID id, String productName, String name, Money price, boolean forSale,
        List<RecipeLine> recipe) {

    static VariantSummary from(ProductVariant variant) {
        List<RecipeLine> recipe = variant.getRecipe().stream()
                .map(item -> new RecipeLine(item.getIngredientId(), item.getQuantity()))
                .toList();
        return new VariantSummary(variant.getId(), variant.getProduct().getName(), variant.getName(),
                variant.getPrice(), variant.isActive() && variant.getProduct().isActive(), recipe);
    }
}
