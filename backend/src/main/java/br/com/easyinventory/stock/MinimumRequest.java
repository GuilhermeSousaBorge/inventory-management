package br.com.easyinventory.stock;

import br.com.easyinventory.shared.api.QuantityRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;

/**
 * Corpo de PUT /api/units/{unitId}/stock/{ingredientId}/minimum.
 *
 * @param minimum null tira o mínimo desta unidade (o ingrediente sai do alerta)
 */
public record MinimumRequest(@Schema(nullable = true) @Valid QuantityRequest minimum) {
}
