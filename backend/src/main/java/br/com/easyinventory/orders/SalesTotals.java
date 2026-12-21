package br.com.easyinventory.orders;

import java.util.List;
import java.util.UUID;

/**
 * Vendas de um período, como o módulo orders entrega ao reports: quantos pedidos foram
 * concluídos e o que cada variação vendeu. Faturamento e ticket médio o reports calcula.
 *
 * @param completedOrders pedidos concluídos no período
 * @param variants        uma linha por variação vendida, sem ordem definida
 */
public record SalesTotals(long completedOrders, List<VariantSales> variants) {

    /**
     * @param quantity     unidades vendidas (soma das quantidades dos itens)
     * @param revenueCents soma de quantidade x preço do momento da venda, em centavos
     */
    public record VariantSales(UUID variantId, String productName, String variantName, long quantity,
            long revenueCents) {
    }
}
