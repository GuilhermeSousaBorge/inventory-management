package br.com.easyinventory.stock;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.Map;
import java.util.UUID;

import br.com.easyinventory.catalog.CatalogRef;
import br.com.easyinventory.catalog.IngredientSummary;
import br.com.easyinventory.shared.domain.MeasureUnit;
import br.com.easyinventory.units.UnitSummary;
import br.com.easyinventory.users.UserSummary;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Um movimento como sai no histórico.
 *
 * quantity tem sinal (negativo é saída) e, como balanceAfter, sai na medida do
 * ingrediente. Os nomes (ingrediente, quem fez, a outra loja) chegam em mapas já
 * carregados pelo service: uma consulta por tipo de nome para a página inteira.
 *
 * @param purchaseId      a compra recebida, só em PURCHASE
 * @param transferId      igual nas duas pontas da transferência
 * @param counterpartUnit a outra loja da transferência: destino no OUT, origem no IN
 * @param orderId         o pedido, na baixa, no estorno e no desperdício de pedido cancelado
 */
public record MovementResponse(UUID id, MovementType type, CatalogRef ingredient, MeasureUnit measureUnit,
        BigDecimal quantity, BigDecimal balanceAfter, @Schema(nullable = true) String reason, UserSummary createdBy,
        ZonedDateTime createdAt, @Schema(nullable = true) UUID purchaseId, @Schema(nullable = true) UUID transferId,
        @Schema(nullable = true) UnitSummary counterpartUnit, @Schema(nullable = true) UUID orderId) {

    static MovementResponse from(StockMovement movement, Names names) {
        IngredientSummary ingredient = names.ingredients().get(movement.getIngredientId());
        return new MovementResponse(movement.getId(), movement.getType(),
                new CatalogRef(ingredient.id(), ingredient.name()), ingredient.measureUnit(),
                ingredient.fromBase(movement.getQuantity()), ingredient.fromBase(movement.getBalanceAfter()),
                movement.getReason(), names.users().get(movement.getCreatedBy()), movement.getCreatedAt(),
                movement.getPurchaseId(), movement.getTransferId(), counterpart(movement, names), movement.getOrderId());
    }

    private static UnitSummary counterpart(StockMovement movement, Names names) {
        if (movement.getCounterpartUnitId() == null) {
            return null;
        }
        return names.units().get(movement.getCounterpartUnitId());
    }

    /** Os nomes que uma página de movimentos precisa, carregados em lote. */
    record Names(Map<UUID, IngredientSummary> ingredients, Map<UUID, UserSummary> users,
            Map<UUID, UnitSummary> units) {
    }
}
