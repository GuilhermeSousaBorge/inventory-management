package br.com.easyinventory.orders;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.menu.ProductService;
import br.com.easyinventory.menu.VariantSummary;
import br.com.easyinventory.orders.Order.ItemData;
import br.com.easyinventory.orders.Order.OrderData;
import br.com.easyinventory.orders.OrderRepository.VariantTotals;
import br.com.easyinventory.orders.OrderResponse.Names;
import br.com.easyinventory.orders.SalesTotals.VariantSales;
import br.com.easyinventory.shared.api.PageResponse;
import br.com.easyinventory.shared.error.InvalidDataException;
import br.com.easyinventory.shared.error.NotFoundException;
import br.com.easyinventory.shared.security.CurrentUser;
import br.com.easyinventory.stock.OrderEntry;
import br.com.easyinventory.stock.StockService;
import br.com.easyinventory.units.UnitService;
import br.com.easyinventory.users.UserService;

/**
 * Regras de pedidos: criar e editar enquanto pendente, mandar para o preparo (baixa no
 * estoque), concluir e cancelar (com estorno, se já tinha baixado).
 *
 * Escopo por unidade: gerente e atendente só veem e mexem nos pedidos das unidades deles.
 * Pedido de outra unidade responde 404, como a própria unidade (não revela que existe).
 *
 * Toda mudança trava o pedido antes (findForUpdate). A ordem dos locks é sempre "pedido,
 * depois saldos", a mesma das compras, então pedidos e compras simultâneos não fazem
 * deadlock entre si.
 */
@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final UnitService unitService;
    private final ProductService productService;
    private final UserService userService;
    private final StockService stockService;

    public OrderService(OrderRepository orderRepository, UnitService unitService, ProductService productService,
            UserService userService, StockService stockService) {
        this.orderRepository = orderRepository;
        this.unitService = unitService;
        this.productService = productService;
        this.userService = userService;
        this.stockService = stockService;
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> list(CurrentUser user, UUID unitId, OrderStatus status, Pageable pageable) {
        if (unitId != null) {
            unitService.requireVisible(user, unitId);
        }
        Page<Order> page = search(user, unitId, status, pageable);
        Names names = namesFor(page.getContent());
        return PageResponse.from(page, order -> OrderResponse.from(order, names));
    }

    @Transactional(readOnly = true)
    public OrderResponse get(CurrentUser user, UUID id) {
        Order order = orderRepository.findById(id)
                .filter(found -> user.canAccessUnit(found.getUnitId()))
                .orElseThrow(OrderService::notFound);
        return toResponse(order);
    }

    @Transactional
    public OrderResponse create(CurrentUser user, CreateOrderRequest request) {
        unitService.requireAccess(user, request.unitId());
        OrderData data = new OrderData(request.notes(), itemsOf(request.items(), Set.of()));
        return toResponse(orderRepository.save(Order.create(request.unitId(), data, user.id())));
    }

    @Transactional
    public OrderResponse update(CurrentUser user, UUID id, UpdateOrderRequest request) {
        Order order = lockForChange(user, id);
        Set<UUID> alreadyInOrder = order.getItems().stream().map(OrderItem::getVariantId)
                .collect(Collectors.toSet());
        order.update(new OrderData(request.notes(), itemsOf(request.items(), alreadyInOrder)));
        return toResponse(order);
    }

    /**
     * Manda para a cozinha e dá a baixa, na mesma transação: se a baixa falhar, o pedido
     * continua PENDING. A ficha lida é a atual de cada variação, mesmo que ela tenha saído
     * do cardápio depois que o pedido foi feito (o pedido já tinha sido aceito).
     */
    @Transactional
    public OrderResponse start(CurrentUser user, UUID id) {
        Order order = lockForChange(user, id);
        order.start(user.id());
        stockService.consumeForOrder(order.getUnitId(), order.getId(), user.id(), consumptionOf(order));
        return toResponse(order);
    }

    @Transactional
    public OrderResponse complete(CurrentUser user, UUID id) {
        Order order = lockForChange(user, id);
        order.complete(user.id());
        return toResponse(order);
    }

    /** Cancela; se o pedido estava em preparo, estorna as baixas (ou as reclassifica como desperdício). */
    @Transactional
    public OrderResponse cancel(CurrentUser user, UUID id, CancelOrderRequest request) {
        Order order = lockForChange(user, id);
        boolean hadConsumed = order.cancel(user.id(), request.reason(), request.stock());
        if (hadConsumed) {
            stockService.reverseOrder(order.getId(), user.id(), order.getCanceledStock(), order.getCancelReason());
        }
        return toResponse(order);
    }

    // ---------- usado pelo módulo reports ----------

    /**
     * Vendas dos pedidos concluídos no período [from, to), com o nome de cada variação. O
     * nome vem do cardápio atual (ProductService.variants): variação renomeada aparece com
     * o nome novo, mas o valor vendido é sempre o do momento da venda.
     */
    @Transactional(readOnly = true)
    public SalesTotals sales(Collection<UUID> unitIds, ZonedDateTime from, ZonedDateTime to) {
        if (unitIds.isEmpty()) {
            return new SalesTotals(0, List.of());
        }
        List<VariantTotals> totals = orderRepository.salesByVariant(unitIds, from, to);
        Map<UUID, VariantSummary> names = productService.variants(totals.stream().map(VariantTotals::getVariantId)
                .collect(Collectors.toSet()));
        List<VariantSales> variants = totals.stream()
                .map(row -> new VariantSales(row.getVariantId(), names.get(row.getVariantId()).productName(),
                        names.get(row.getVariantId()).name(), row.getQuantity(), row.getRevenueCents()))
                .toList();
        return new SalesTotals(orderRepository.countCompleted(unitIds, from, to), variants);
    }

    // ---------- apoio ----------

    private Page<Order> search(CurrentUser user, UUID unitId, OrderStatus status, Pageable pageable) {
        if (user.isAdmin()) {
            return orderRepository.search(unitId, status, pageable);
        }
        return orderRepository.searchWithin(user.unitIds(), unitId, status, pageable);
    }

    /**
     * Trava o pedido e confere o acesso à unidade dele. A unidade precisa estar ativa
     * (requireAccess): loja desativada não vende.
     */
    private Order lockForChange(CurrentUser user, UUID id) {
        Order order = orderRepository.findForUpdate(id)
                .filter(found -> user.canAccessUnit(found.getUnitId()))
                .orElseThrow(OrderService::notFound);
        unitService.requireAccess(user, order.getUnitId());
        return order;
    }

    /**
     * Confere os itens e copia o preço atual. Variação nova no pedido precisa estar à
     * venda (produto e variação ativos). Ao editar, manter uma variação que já estava no
     * pedido é permitido mesmo se ela saiu do cardápio depois.
     */
    private List<ItemData> itemsOf(List<OrderItemRequest> requests, Set<UUID> keepEvenIfUnavailable) {
        Map<UUID, VariantSummary> variants = productService.variants(
                requests.stream().map(OrderItemRequest::variantId).collect(Collectors.toSet()));
        return requests.stream().map(request -> {
            VariantSummary variant = variants.get(request.variantId());
            if (variant == null || !(variant.forSale() || keepEvenIfUnavailable.contains(variant.id()))) {
                throw new InvalidDataException("Item fora do cardápio", "INVALID_VARIANT");
            }
            return new ItemData(variant.id(), request.quantity(), variant.price());
        }).toList();
    }

    /**
     * Quanto o pedido consome de cada ingrediente: ficha x quantidade, somando quando dois
     * itens usam o mesmo ingrediente (uma Margherita e uma Calabresa gastam a mesma massa).
     * Um movimento por ingrediente deixa o histórico mais limpo e trava cada saldo uma vez só.
     */
    private List<OrderEntry> consumptionOf(Order order) {
        Map<UUID, VariantSummary> variants = productService.variants(
                order.getItems().stream().map(OrderItem::getVariantId).toList());
        Map<UUID, BigDecimal> totals = order.getItems().stream()
                .flatMap(item -> variants.get(item.getVariantId()).recipe().stream()
                        .map(line -> Map.entry(line.ingredientId(),
                                line.baseQuantity().multiply(BigDecimal.valueOf(item.getQuantity())))))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, BigDecimal::add));
        return totals.entrySet().stream()
                .map(total -> new OrderEntry(total.getKey(), total.getValue()))
                .toList();
    }

    private OrderResponse toResponse(Order order) {
        return OrderResponse.from(order, namesFor(List.of(order)));
    }

    /** Uma consulta por tipo de nome para a página toda. */
    private Names namesFor(List<Order> orders) {
        Set<UUID> userIds = orders.stream()
                .flatMap(order -> Stream.of(order.getCreatedBy(), order.getStartedBy(), order.getClosedBy()))
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(HashSet::new));
        Set<UUID> variantIds = orders.stream()
                .flatMap(order -> order.getItems().stream())
                .map(OrderItem::getVariantId)
                .collect(Collectors.toCollection(HashSet::new));
        Set<UUID> unitIds = orders.stream().map(Order::getUnitId).collect(Collectors.toCollection(HashSet::new));
        return new Names(unitService.summaries(unitIds), userService.summaries(userIds),
                productService.variants(variantIds));
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Pedido não encontrado", "ORDER_NOT_FOUND");
    }
}
