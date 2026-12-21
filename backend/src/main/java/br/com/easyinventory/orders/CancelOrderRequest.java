package br.com.easyinventory.orders;

import br.com.easyinventory.stock.CanceledOrderStock;
import jakarta.validation.constraints.Size;

/**
 * Corpo de POST /api/orders/{id}/cancel.
 *
 * @param reason obrigatório se o pedido já estava em preparo (Order.cancel confere)
 * @param stock  o que acontece com os ingredientes de um pedido em preparo: RETURN (voltam
 *               ao estoque, o padrão quando vazio) ou DISCARD (viram desperdício). Ignorado
 *               antes do preparo, quando nada saiu do estoque.
 */
public record CancelOrderRequest(
        @Size(max = Order.CANCEL_REASON_MAX_LENGTH) String reason,
        CanceledOrderStock stock) {
}
