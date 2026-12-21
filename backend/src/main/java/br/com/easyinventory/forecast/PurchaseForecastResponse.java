package br.com.easyinventory.forecast;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import br.com.easyinventory.catalog.CatalogRef;
import br.com.easyinventory.shared.domain.MeasureUnit;
import br.com.easyinventory.units.UnitSummary;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Previsão de compras de uma unidade, como sai na API. Traz todos os ingredientes ativos
 * que a unidade já movimentou, inclusive os que não precisam de compra (sugestão zero): a
 * tela decide o que mostrar.
 *
 * @param days        dias que a compra precisa cobrir
 * @param historyFrom primeiro dia do histórico usado na média
 * @param historyTo   último dia (ontem: hoje ainda não terminou)
 */
public record PurchaseForecastResponse(UnitSummary unit, int days, LocalDate historyFrom, LocalDate historyTo,
        List<ForecastLine> lines) {

    /**
     * Quantidades na medida do ingrediente (measureUnit).
     *
     * @param supplier           fornecedor padrão; null se não há ou se foi desativado
     * @param historyDays        dias de histórico deste ingrediente, de 0 a 28
     * @param dailyAverage       média usada por dia; null com menos de 7 dias de histórico
     * @param balance            saldo atual, com sinal
     * @param needsAdjustment    saldo negativo: contou como zero e precisa de contagem
     * @param pendingQuantity    já comprado e ainda não recebido
     * @param suggestedQuantity  quanto comprar; null com menos de 7 dias de histórico
     * @param estimatedCostCents custo da sugestão pelo custo médio; null sem compra anterior
     */
    public record ForecastLine(CatalogRef ingredient, @Schema(nullable = true) CatalogRef supplier,
            MeasureUnit measureUnit, int historyDays, @Schema(nullable = true) BigDecimal dailyAverage,
            BigDecimal balance, boolean needsAdjustment, @Schema(nullable = true) BigDecimal minimumQuantity,
            BigDecimal pendingQuantity, @Schema(nullable = true) BigDecimal suggestedQuantity,
            @Schema(nullable = true) Long estimatedCostCents) {
    }
}
