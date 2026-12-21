package br.com.easyinventory.orders;

import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Um item no corpo do pedido: a variação vendida e quantas. O preço vem do cardápio. */
public record OrderItemRequest(@NotNull UUID variantId, @NotNull @Min(1) @Max(99) Integer quantity) {
}
