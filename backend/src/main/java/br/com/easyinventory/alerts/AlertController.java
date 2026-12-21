package br.com.easyinventory.alerts;

import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.easyinventory.shared.api.PageResponse;
import br.com.easyinventory.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.Parameter;

/**
 * Alertas de estoque para o painel do Início e o contador do menu. Todos os perfis veem,
 * cada um nas suas unidades: o atendente também precisa saber que a mussarela acabou.
 */
@RestController
@RequestMapping("/api/alerts/stock")
public class AlertController {

    private final AlertService alertService;

    public AlertController(AlertService alertService) {
        this.alertService = alertService;
    }

    /**
     * Lista paginada, negativos primeiro e depois por nome do ingrediente. A ordem é fixa
     * (vem da consulta), então o parâmetro sort é ignorado.
     *
     * @param unitId só esta unidade; sem ele, todas as unidades ativas de quem pergunta
     */
    @GetMapping
    public PageResponse<StockAlertResponse> list(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) UUID unitId, @ParameterObject Pageable pageable) {
        return alertService.stockAlerts(user, unitId, Pageable.ofSize(pageable.getPageSize())
                .withPage(pageable.getPageNumber()));
    }

    /** Só os totais, leve o bastante para o menu pedir a cada troca de tela. */
    @GetMapping("/summary")
    public StockAlertSummary summary(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) UUID unitId) {
        return alertService.stockSummary(user, unitId);
    }
}
