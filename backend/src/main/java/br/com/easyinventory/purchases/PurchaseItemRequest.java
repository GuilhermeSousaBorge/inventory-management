package br.com.easyinventory.purchases;

import java.util.UUID;

import br.com.easyinventory.shared.api.QuantityRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Um item no corpo da compra.
 *
 * @param totalCents preço total do item em centavos (R$ 112,50 = 11250). Zero vale para
 *                   brinde ou bonificação. O teto de R$ 10 milhões por item barra erro
 *                   de digitação absurdo antes de chegar ao banco.
 */
public record PurchaseItemRequest(
        @NotNull UUID ingredientId,
        @NotNull @Valid QuantityRequest quantity,
        @NotNull @PositiveOrZero @Max(1_000_000_000L) Long totalCents) {
}
