package br.com.easyinventory.stock;

import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.easyinventory.shared.api.PageResponse;
import br.com.easyinventory.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;

/**
 * Saldo e estoque mínimo de uma unidade. A unidade vem na rota (/api/units/{unitId}/...)
 * porque todo estoque é de uma loja; o service confere se a pessoa tem acesso a ela.
 *
 * Consultar: qualquer perfil. Definir mínimo: admin e gerente.
 */
@RestController
@RequestMapping("/api/units/{unitId}/stock")
public class StockController {

    private final StockService stockService;

    public StockController(StockService stockService) {
        this.stockService = stockService;
    }

    /**
     * @param belowMinimum true lista só o que está abaixo do mínimo (a lista de reposição)
     */
    @GetMapping
    public PageResponse<StockItemResponse> list(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @PathVariable UUID unitId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(defaultValue = "false") boolean belowMinimum,
            @ParameterObject @PageableDefault(sort = "name") Pageable pageable) {
        return stockService.list(user, unitId, search, categoryId, belowMinimum, pageable);
    }

    @PutMapping("/{ingredientId}/minimum")
    @PreAuthorize(StockAccess.CAN_OPERATE)
    public StockItemResponse defineMinimum(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @PathVariable UUID unitId, @PathVariable UUID ingredientId, @RequestBody @Valid MinimumRequest request) {
        return stockService.defineMinimum(user, unitId, ingredientId, request);
    }
}
