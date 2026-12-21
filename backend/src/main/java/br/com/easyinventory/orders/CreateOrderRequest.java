package br.com.easyinventory.orders;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Corpo de POST /api/orders. A unidade é escolhida aqui e não muda depois. */
public record CreateOrderRequest(
        @NotNull UUID unitId,
        @Size(max = Order.NOTES_MAX_LENGTH) String notes,
        @NotEmpty @Size(max = 50) List<@Valid @NotNull OrderItemRequest> items) {
}
