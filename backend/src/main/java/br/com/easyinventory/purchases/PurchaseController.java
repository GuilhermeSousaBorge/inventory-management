package br.com.easyinventory.purchases;

import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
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
 * Rotas de compras. Só admin e gerente (o @PreAuthorize na classe vale para todas).
 *
 * Diferente do estoque, a rota não fica embaixo de /api/units/{unitId}: a lista do admin
 * mostra compras de todas as lojas, e a unidade é um filtro (?unitId=).
 *
 * receive e cancel são POST em subrecursos porque são mudanças de estado com nome
 * próprio, e não edições de campo.
 */
@RestController
@RequestMapping("/api/purchases")
@PreAuthorize(PurchaseAccess.CAN_MANAGE)
public class PurchaseController {

    private final PurchaseService purchaseService;

    public PurchaseController(PurchaseService purchaseService) {
        this.purchaseService = purchaseService;
    }

    @GetMapping
    public PageResponse<PurchaseResponse> list(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) UUID unitId,
            @RequestParam(required = false) PurchaseStatus status,
            @RequestParam(required = false) UUID supplierId,
            @ParameterObject @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return purchaseService.list(user, unitId, status, supplierId, pageable);
    }

    @GetMapping("/{id}")
    public PurchaseResponse get(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @PathVariable UUID id) {
        return purchaseService.get(user, id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PurchaseResponse create(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @RequestBody @Valid CreatePurchaseRequest request) {
        return purchaseService.create(user, request);
    }

    @PutMapping("/{id}")
    public PurchaseResponse update(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @PathVariable UUID id, @RequestBody @Valid UpdatePurchaseRequest request) {
        return purchaseService.update(user, id, request);
    }

    @PostMapping("/{id}/receive")
    public PurchaseResponse receive(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @PathVariable UUID id) {
        return purchaseService.receive(user, id);
    }

    @PostMapping("/{id}/cancel")
    public PurchaseResponse cancel(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @PathVariable UUID id) {
        return purchaseService.cancel(user, id);
    }
}
