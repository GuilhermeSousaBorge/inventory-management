package br.com.easyinventory.purchases;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Corpo de PUT /api/purchases/{id}: edição completa de uma compra pendente.
 * Sem unitId, de propósito: a unidade da compra não muda.
 */
public record UpdatePurchaseRequest(
        @NotNull UUID supplierId,
        @Size(max = Purchase.NOTES_MAX_LENGTH) String notes,
        @NotEmpty @Size(max = 100) List<@Valid @NotNull PurchaseItemRequest> items) {
}
