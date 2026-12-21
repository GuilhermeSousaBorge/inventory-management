package br.com.easyinventory.alerts;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.shared.api.PageResponse;
import br.com.easyinventory.shared.security.CurrentUser;
import br.com.easyinventory.stock.StockAlertCounts;
import br.com.easyinventory.stock.StockAlertRow;
import br.com.easyinventory.stock.StockService;
import br.com.easyinventory.units.UnitService;
import br.com.easyinventory.units.UnitSummary;

/**
 * Alerta de estoque baixo (RF03, decisão da F4): calculado na hora a partir dos saldos,
 * sem tabela própria.
 *
 * Por que não uma tabela de alertas ("lido", "resolvido"): o alerta é só um jeito de ver
 * o saldo. Guardar uma cópia obrigaria a manter as duas coisas em sincronia a cada
 * movimento, e um alerta "resolvido" com o saldo ainda baixo seria mentira. Quando houver
 * aviso por e-mail ou WhatsApp (F5), aí sim será preciso lembrar o que já foi avisado.
 *
 * Este módulo decide o alcance (quais unidades a pessoa enxerga, pelo UnitService) e o
 * formato da resposta. Os saldos vêm do StockService, porque só o módulo stock lê
 * stock_balances (docs/arquitetura.md).
 */
@Service
public class AlertService {

    private final StockService stockService;
    private final UnitService unitService;

    public AlertService(StockService stockService, UnitService unitService) {
        this.stockService = stockService;
        this.unitService = unitService;
    }

    /**
     * @param unitId só esta unidade; null para todas as que a pessoa enxerga
     */
    @Transactional(readOnly = true)
    public PageResponse<StockAlertResponse> stockAlerts(CurrentUser user, UUID unitId, Pageable pageable) {
        PageResponse<StockAlertRow> rows = stockService.alerts(scope(user, unitId), pageable);
        Set<UUID> unitIds = rows.content().stream().map(StockAlertRow::unitId).collect(Collectors.toSet());
        Map<UUID, UnitSummary> units = unitService.summaries(unitIds);
        return rows.map(row -> StockAlertResponse.from(row, units));
    }

    @Transactional(readOnly = true)
    public StockAlertSummary stockSummary(CurrentUser user, UUID unitId) {
        StockAlertCounts counts = stockService.alertCounts(scope(user, unitId));
        return new StockAlertSummary(counts.belowMinimum(), counts.needsAdjustment(), counts.total());
    }

    /**
     * Unidades consultadas: as ativas que a pessoa enxerga, ou só a pedida. Pedir uma
     * unidade fora do alcance responde 404, como no resto do sistema.
     */
    private Set<UUID> scope(CurrentUser user, UUID unitId) {
        if (unitId == null) {
            return unitService.activeIdsVisibleTo(user);
        }
        unitService.requireAccess(user, unitId);
        return Set.of(unitId);
    }
}
