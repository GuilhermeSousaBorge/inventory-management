package br.com.easyinventory.stock;

import java.util.UUID;

import br.com.easyinventory.shared.api.QuantityRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Corpo de POST /api/units/{unitId}/movements/adjustments.
 *
 * A pessoa informa o que CONTOU na prateleira, e não a diferença: o sistema calcula
 * quanto entra ou sai. Contar é o que ela faz de fato; fazer a conta de cabeça é onde
 * o erro aparece.
 *
 * @param countedQuantity a contagem física; pode ser zero ("acabou")
 * @param reason          obrigatório: "contagem mensal", "erro no recebimento"
 */
public record AdjustmentRequest(
        @NotNull UUID ingredientId,
        @NotNull @Valid QuantityRequest countedQuantity,
        @NotBlank @Size(max = StockMovement.REASON_MAX_LENGTH) String reason) {
}
