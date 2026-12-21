package br.com.easyinventory.orders;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Corpo de PUT /api/orders/{id}: edição completa de um pedido pendente. Sem unitId, de propósito. */
public record UpdateOrderRequest(
        @Size(max = Order.NOTES_MAX_LENGTH) String notes,
        @NotEmpty @Size(max = 50) List<@Valid @NotNull OrderItemRequest> items) {
}
