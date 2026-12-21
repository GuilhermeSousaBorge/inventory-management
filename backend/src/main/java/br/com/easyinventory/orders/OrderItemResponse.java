package br.com.easyinventory.orders;

import java.util.UUID;

import br.com.easyinventory.menu.VariantSummary;

/**
 * Um item como sai na API.
 *
 * @param productName    nome atual do produto ("Margherita")
 * @param variantName    nome da variação ("G")
 * @param unitPriceCents preço de uma, no momento da venda
 * @param subtotalCents  preço x quantidade
 */
public record OrderItemResponse(UUID variantId, String productName, String variantName, int quantity,
        long unitPriceCents, long subtotalCents) {

    static OrderItemResponse from(OrderItem item, VariantSummary variant) {
        return new OrderItemResponse(item.getVariantId(), variant.productName(), variant.name(), item.getQuantity(),
                item.getUnitPrice().cents(), item.subtotal().cents());
    }
}
