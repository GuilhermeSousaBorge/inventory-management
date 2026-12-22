package br.com.easyinventory.stock;

import java.time.ZonedDateTime;
import java.util.UUID;

/**
 * Quando um ingrediente foi usado pela primeira vez numa unidade (baixa de pedido ou
 * desperdício). A previsão de compras usa para saber quantos dias de histórico existem.
 */
public record FirstUse(UUID ingredientId, ZonedDateTime usedAt) {
}
