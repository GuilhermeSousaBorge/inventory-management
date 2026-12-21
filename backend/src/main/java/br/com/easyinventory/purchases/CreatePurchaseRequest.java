package br.com.easyinventory.purchases;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Corpo de POST /api/purchases. A unidade é escolhida aqui e não muda depois. */
public record CreatePurchaseRequest(
        @NotNull UUID unitId,
        @NotNull UUID supplierId,
        @Size(max = Purchase.NOTES_MAX_LENGTH) String notes,
        @NotEmpty @Size(max = 100) List<@Valid @NotNull PurchaseItemRequest> items) {
}
