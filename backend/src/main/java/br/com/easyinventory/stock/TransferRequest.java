package br.com.easyinventory.stock;

import java.util.UUID;

import br.com.easyinventory.shared.api.QuantityRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Corpo de POST /api/units/{unitId}/movements/transfers. A unidade da rota é a origem.
 *
 * @param destinationUnitId qualquer unidade ativa, mesmo fora do vínculo de quem envia
 */
public record TransferRequest(
        @NotNull UUID ingredientId,
        @NotNull UUID destinationUnitId,
        @NotNull @Valid QuantityRequest quantity,
        @Size(max = StockMovement.REASON_MAX_LENGTH) String reason) {
}
