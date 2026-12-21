package br.com.easyinventory.purchases;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Quanto de um ingrediente já foi comprado e ainda não chegou (compras PENDING). Na medida
 * base (g, ml, un).
 */
public record PendingQuantity(UUID ingredientId, BigDecimal quantity) {
}
