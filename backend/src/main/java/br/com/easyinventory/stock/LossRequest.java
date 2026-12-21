package br.com.easyinventory.stock;

import java.util.UUID;

import br.com.easyinventory.shared.api.QuantityRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Corpo de POST /api/units/{unitId}/movements/losses.
 *
 * @param type   WASTE (desperdício no preparo) ou SPOILAGE (descarte por validade)
 * @param reason opcional: "massa queimada", "queijo mofado"
 */
public record LossRequest(
        @NotNull UUID ingredientId,
        @NotNull MovementType type,
        @NotNull @Valid QuantityRequest quantity,
        @Size(max = StockMovement.REASON_MAX_LENGTH) String reason) {
}
