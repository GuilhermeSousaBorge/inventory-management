package br.com.easyinventory.reports;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import br.com.easyinventory.units.UnitSummary;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Relatório de vendas: pedidos concluídos no período (pela data de conclusão), quanto
 * faturaram e o ranking das variações. Pedido cancelado não entra.
 *
 * @param unit               a unidade filtrada; null quando soma todas as que a pessoa enxerga
 * @param averageTicketCents faturamento / pedidos, arredondado ao centavo; 0 sem pedidos
 * @param lines              do maior para o menor faturamento
 */
public record SalesReport(LocalDate from, LocalDate to, @Schema(nullable = true) UnitSummary unit,
        long completedOrders, long revenueCents, long averageTicketCents, List<SalesLine> lines) {

    public record SalesLine(UUID variantId, String productName, String variantName, long quantity, long revenueCents) {
    }
}
