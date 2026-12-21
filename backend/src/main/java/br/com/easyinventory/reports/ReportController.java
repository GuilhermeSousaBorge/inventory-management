package br.com.easyinventory.reports;

import java.time.LocalDate;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.easyinventory.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.Parameter;

/**
 * Relatórios, só para admin e gerente (docs/dominio.md, "Perfis"). O atendente recebe 403.
 *
 * Todos recebem os mesmos filtros:
 *   - unitId: uma unidade; sem ele, soma todas as que a pessoa enxerga;
 *   - from e to: dias (2026-12-01), os dois incluídos, no fuso da pizzaria. Sem eles,
 *     os últimos 30 dias até hoje. No máximo 366 dias (INVALID_PERIOD).
 */
@RestController
@RequestMapping("/api/reports")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/consumption")
    public ConsumptionReport consumption(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) UUID unitId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reportService.consumption(user, unitId, from, to);
    }

    @GetMapping("/losses")
    public LossReport losses(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) UUID unitId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reportService.losses(user, unitId, from, to);
    }

    @GetMapping("/sales")
    public SalesReport sales(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) UUID unitId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reportService.sales(user, unitId, from, to);
    }
}
