package br.com.easyinventory.orders;

import java.time.ZonedDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import br.com.easyinventory.menu.VariantSummary;
import br.com.easyinventory.stock.CanceledOrderStock;
import br.com.easyinventory.units.UnitSummary;
import br.com.easyinventory.users.UserSummary;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Um pedido como sai na API, com os nomes já resolvidos.
 *
 * @param totalCents    soma dos itens, em centavos
 * @param startedBy     quem mandou para o preparo (quando o estoque baixou); null antes disso
 * @param closedBy      quem concluiu ou cancelou; null enquanto aberto
 * @param canceledStock RETURN ou DISCARD, só em pedido cancelado durante o preparo
 */
public record OrderResponse(UUID id, UnitSummary unit, OrderStatus status, @Schema(nullable = true) String notes,
        List<OrderItemResponse> items, long totalCents, UserSummary createdBy, ZonedDateTime createdAt,
        @Schema(nullable = true) UserSummary startedBy, @Schema(nullable = true) ZonedDateTime startedAt,
        @Schema(nullable = true) UserSummary closedBy, @Schema(nullable = true) ZonedDateTime closedAt,
        @Schema(nullable = true) String cancelReason, @Schema(nullable = true) CanceledOrderStock canceledStock) {

    static OrderResponse from(Order order, Names names) {
        List<OrderItemResponse> items = order.getItems().stream()
                .map(item -> OrderItemResponse.from(item, names.variants().get(item.getVariantId())))
                // ordem fixa (produto, variação), para a tela não mudar a cada requisição
                .sorted(Comparator.comparing(OrderItemResponse::productName)
                        .thenComparing(OrderItemResponse::variantName))
                .toList();
        return new OrderResponse(order.getId(), names.units().get(order.getUnitId()), order.getStatus(),
                order.getNotes(), items, order.total().cents(), names.users().get(order.getCreatedBy()),
                order.getCreatedAt(), user(order.getStartedBy(), names), order.getStartedAt(),
                user(order.getClosedBy(), names), order.getClosedAt(), order.getCancelReason(),
                order.getCanceledStock());
    }

    private static UserSummary user(UUID id, Names names) {
        if (id == null) {
            return null;
        }
        return names.users().get(id);
    }

    /** Os nomes de uma página de pedidos, carregados em lote (uma consulta por tipo). */
    record Names(Map<UUID, UnitSummary> units, Map<UUID, UserSummary> users, Map<UUID, VariantSummary> variants) {
    }
}
