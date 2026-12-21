package br.com.easyinventory.reports;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import br.com.easyinventory.catalog.CatalogRef;
import br.com.easyinventory.shared.domain.MeasureUnit;
import br.com.easyinventory.units.UnitSummary;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Relatório de consumo: quanto de cada ingrediente os pedidos gastaram no período, e
 * quanto isso custou pelo custo médio das compras.
 *
 * Consumo = baixas (ORDER_CONSUMPTION) menos estornos (ORDER_REVERSAL). Um pedido
 * cancelado em preparo devolve o que tinha baixado, então não conta como consumo; se foi
 * descartado, aparece no relatório de perdas.
 *
 * @param unit           a unidade filtrada; null quando soma todas as que a pessoa enxerga
 * @param totalCostCents soma dos custos conhecidos (ingrediente sem compra fica de fora)
 * @param missingCost    true se algum ingrediente da lista não tem custo (nunca foi comprado
 *                       até o fim do período): o total está incompleto
 */
public record ConsumptionReport(LocalDate from, LocalDate to, @Schema(nullable = true) UnitSummary unit,
        long totalCostCents, boolean missingCost, List<ConsumptionLine> lines) {

    /**
     * @param quantity  na medida do ingrediente (measureUnit)
     * @param costCents null quando o ingrediente não tem compra recebida para calcular o custo
     */
    public record ConsumptionLine(CatalogRef ingredient, MeasureUnit measureUnit, BigDecimal quantity,
            @Schema(nullable = true) Long costCents) {
    }
}
