package br.com.easyinventory.stock;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Quanto de um ingrediente um pedido consome, como o módulo orders o entrega ao
 * StockService: já somado entre os itens do pedido e na medida base.
 */
public record OrderEntry(UUID ingredientId, BigDecimal baseQuantity) {
}
