package br.com.easyinventory.forecast;

import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.easyinventory.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.Parameter;

/**
 * Previsão de compras (RF08), só para admin e gerente, como as compras. Fica embaixo da
 * unidade porque a conta parte do saldo, que é sempre de uma loja.
 *
 * Só lê: a compra é criada pela pessoa, em POST /api/purchases, depois de conferir.
 */
@RestController
@RequestMapping("/api/units/{unitId}/purchase-forecast")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
public class ForecastController {

    private final ForecastService forecastService;

    public ForecastController(ForecastService forecastService) {
        this.forecastService = forecastService;
    }

    /** @param days dias que a compra precisa cobrir, contando a entrega (1 a 60, padrão 7) */
    @GetMapping
    public PurchaseForecastResponse forecast(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @PathVariable UUID unitId, @RequestParam(defaultValue = "7") int days) {
        return forecastService.forecast(user, unitId, days);
    }
}
