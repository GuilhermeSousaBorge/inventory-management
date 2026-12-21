package br.com.easyinventory.purchases;

import java.time.ZonedDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import br.com.easyinventory.catalog.CatalogRef;
import br.com.easyinventory.catalog.IngredientSummary;
import br.com.easyinventory.units.UnitSummary;
import br.com.easyinventory.users.UserSummary;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Uma compra como sai na API, com os nomes já resolvidos.
 *
 * @param totalCents soma dos itens, em centavos
 * @param closedBy   quem recebeu ou cancelou; null enquanto PENDING
 */
public record PurchaseResponse(UUID id, UnitSummary unit, CatalogRef supplier, PurchaseStatus status,
        @Schema(nullable = true) String notes, List<PurchaseItemResponse> items, long totalCents,
        UserSummary createdBy, ZonedDateTime createdAt, @Schema(nullable = true) UserSummary closedBy,
        @Schema(nullable = true) ZonedDateTime closedAt) {

    static PurchaseResponse from(Purchase purchase, Names names) {
        List<PurchaseItemResponse> items = purchase.getItems().stream()
                .map(item -> PurchaseItemResponse.from(item, names.ingredients().get(item.getIngredientId())))
                // ordem alfabética, para a tela não mudar a cada requisição
                .sorted(Comparator.comparing(item -> item.ingredient().name()))
                .toList();
        return new PurchaseResponse(purchase.getId(), names.units().get(purchase.getUnitId()),
                names.suppliers().get(purchase.getSupplierId()), purchase.getStatus(), purchase.getNotes(), items,
                purchase.total().cents(), names.users().get(purchase.getCreatedBy()), purchase.getCreatedAt(),
                closedBy(purchase, names), purchase.getClosedAt());
    }

    private static UserSummary closedBy(Purchase purchase, Names names) {
        if (purchase.getClosedBy() == null) {
            return null;
        }
        return names.users().get(purchase.getClosedBy());
    }

    /** Os nomes de uma página de compras, carregados em lote (uma consulta por tipo). */
    record Names(Map<UUID, UnitSummary> units, Map<UUID, CatalogRef> suppliers, Map<UUID, UserSummary> users,
            Map<UUID, IngredientSummary> ingredients) {
    }
}
