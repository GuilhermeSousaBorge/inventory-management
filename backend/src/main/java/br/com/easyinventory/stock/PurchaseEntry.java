package br.com.easyinventory.stock;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Um item de compra recebida, como o módulo purchases o entrega ao StockService:
 * ingrediente e quantidade já na medida base.
 */
public record PurchaseEntry(UUID ingredientId, BigDecimal baseQuantity) {
}
