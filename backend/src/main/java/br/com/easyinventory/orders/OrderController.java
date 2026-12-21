package br.com.easyinventory.orders;

import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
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
 * Rotas de pedidos. Os três perfis usam todas (decisão da F3: no balcão, quem cria,
 * avança e cancela costuma ser o atendente). O escopo por unidade fica no service.
 *
 * Como compras, a rota não fica embaixo de /api/units/{unitId}: o admin lista pedidos de
 * todas as lojas, e a unidade é um filtro. start, complete e cancel são POST em
 * subrecursos porque são mudanças de estado com nome próprio.
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public PageResponse<OrderResponse> list(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) UUID unitId,
            @RequestParam(required = false) OrderStatus status,
            @ParameterObject @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return orderService.list(user, unitId, status, pageable);
    }

    @GetMapping("/{id}")
    public OrderResponse get(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @PathVariable UUID id) {
        return orderService.get(user, id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse create(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @RequestBody @Valid CreateOrderRequest request) {
        return orderService.create(user, request);
    }

    @PutMapping("/{id}")
    public OrderResponse update(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @PathVariable UUID id, @RequestBody @Valid UpdateOrderRequest request) {
        return orderService.update(user, id, request);
    }

    /** Manda para a cozinha: é aqui que o estoque baixa pela ficha técnica. */
    @PostMapping("/{id}/start")
    public OrderResponse start(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @PathVariable UUID id) {
        return orderService.start(user, id);
    }

    @PostMapping("/{id}/complete")
    public OrderResponse complete(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @PathVariable UUID id) {
        return orderService.complete(user, id);
    }

    @PostMapping("/{id}/cancel")
    public OrderResponse cancel(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser user,
            @PathVariable UUID id, @RequestBody @Valid CancelOrderRequest request) {
        return orderService.cancel(user, id, request);
    }
}
