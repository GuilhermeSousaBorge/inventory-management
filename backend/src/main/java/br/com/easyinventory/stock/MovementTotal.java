package br.com.easyinventory.stock;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Soma dos movimentos de um ingrediente, de um tipo, num período (base dos relatórios).
 *
 * @param quantity soma com sinal, na medida base: uma saída soma negativo
 */
public record MovementTotal(UUID ingredientId, MovementType type, BigDecimal quantity) {
}
