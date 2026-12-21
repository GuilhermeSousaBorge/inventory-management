package br.com.easyinventory.reports;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import br.com.easyinventory.catalog.CatalogRef;
import br.com.easyinventory.shared.domain.MeasureUnit;
import br.com.easyinventory.units.UnitSummary;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Relatório de perdas: desperdício no preparo (WASTE) e descarte por validade (SPOILAGE)
 * de cada ingrediente, separados porque pedem ações diferentes (treinar a equipe ou
 * comprar menos). O descarte de um pedido cancelado em preparo entra como desperdício.
 *
 * @param unit        a unidade filtrada; null quando soma todas as que a pessoa enxerga
 * @param missingCost true se algum ingrediente não tem custo: os totais estão incompletos
 */
public record LossReport(LocalDate from, LocalDate to, @Schema(nullable = true) UnitSummary unit,
        long wasteCostCents, long spoilageCostCents, boolean missingCost, List<LossLine> lines) {

    /**
     * Quantidades na medida do ingrediente, positivas (o quanto se perdeu). Custos null
     * quando o ingrediente não tem compra recebida.
     */
    public record LossLine(CatalogRef ingredient, MeasureUnit measureUnit, BigDecimal wasteQuantity,
            BigDecimal spoilageQuantity, @Schema(nullable = true) Long wasteCostCents,
            @Schema(nullable = true) Long spoilageCostCents) {
    }
}
