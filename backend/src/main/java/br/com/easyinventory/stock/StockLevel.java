package br.com.easyinventory.stock;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Saldo e mínimo de um ingrediente numa unidade, para outros módulos fazerem contas (a
 * previsão de compras) sem receber a entidade. Quantidades na medida base (g, ml, un).
 *
 * @param minimumQuantity null quando a unidade não definiu mínimo
 */
public record StockLevel(UUID ingredientId, BigDecimal quantity, BigDecimal minimumQuantity) {
}
