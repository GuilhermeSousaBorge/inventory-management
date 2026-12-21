package br.com.easyinventory.stock;

import java.time.ZonedDateTime;
import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.easyinventory.shared.api.PageResponse;
import br.com.easyinventory.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;

/**
 * Histórico e registro de movimentações de uma unidade.
 *
 * Cada tipo de movimento manual tem a sua rota (losses, adjustments, transfers) em vez
 * de um POST genérico com "type": cada um tem campos e regras diferentes, e um corpo
 * próprio deixa isso claro no OpenAPI e no formulário. Compra não entra aqui: ela dá
 * entrada ao ser recebida (POST /api/purchases/{id}/receive).
 *
 * Não existe PUT nem DELETE: movimento errado se corrige com outro movimento (ajuste).
 */
@RestController
@RequestMapping("/api/units/{unitId}/movements")
public class MovementController {

    private final StockService stockService;

    public MovementController(StockService stockService) {
        this.stockService = stockService;
    }

    /**
     * @param orderId só os movimentos de um pedido (baixa, estorno, descarte)
     * @param from    início do período, inclusive (ISO 8601 com fuso: 2026-12-01T00:00:00-03:00)
     * @param to      fim do período, exclusive
     */
    @GetMapping
    public PageResponse<MovementResponse> list(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @PathVariable UUID unitId,
            @RequestParam(required = false) UUID ingredientId,
            @RequestParam(required = false) MovementType type,
            @RequestParam(required = false) UUID orderId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) ZonedDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) ZonedDateTime to,
            @ParameterObject @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return stockService.movements(user, unitId, ingredientId, type, orderId, from, to, pageable);
    }

    @PostMapping("/losses")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(StockAccess.CAN_OPERATE)
    public MovementResponse registerLoss(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @PathVariable UUID unitId, @RequestBody @Valid LossRequest request) {
        return stockService.registerLoss(user, unitId, request);
    }

    @PostMapping("/adjustments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(StockAccess.CAN_OPERATE)
    public MovementResponse adjust(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @PathVariable UUID unitId, @RequestBody @Valid AdjustmentRequest request) {
        return stockService.adjust(user, unitId, request);
    }

    /** Responde com o movimento de saída (TRANSFER_OUT); a entrada no destino tem o mesmo transferId. */
    @PostMapping("/transfers")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(StockAccess.CAN_OPERATE)
    public MovementResponse transfer(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @PathVariable UUID unitId, @RequestBody @Valid TransferRequest request) {
        return stockService.transfer(user, unitId, request);
    }
}
