package br.com.easyinventory.stock;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.catalog.IngredientService;
import br.com.easyinventory.catalog.IngredientSummary;
import br.com.easyinventory.shared.api.PageResponse;
import br.com.easyinventory.shared.api.QuantityRequest;
import br.com.easyinventory.shared.api.SearchPattern;
import br.com.easyinventory.shared.audit.AuditAction;
import br.com.easyinventory.shared.audit.AuditEntity;
import br.com.easyinventory.shared.audit.AuditEvent;
import br.com.easyinventory.shared.error.BusinessRuleException;
import br.com.easyinventory.shared.error.InvalidDataException;
import br.com.easyinventory.shared.security.CurrentUser;
import br.com.easyinventory.stock.MovementResponse.Names;
import br.com.easyinventory.stock.StockMovement.BalanceChange;
import br.com.easyinventory.units.UnitService;
import br.com.easyinventory.units.UnitSummary;
import br.com.easyinventory.users.UserService;

/**
 * Regras do estoque: saldo por unidade, estoque mínimo e movimentações.
 *
 * Todo método que muda saldo segue o mesmo roteiro:
 *   1. confere a unidade (UnitService) e o ingrediente (IngredientService);
 *   2. converte a quantidade digitada para a medida base;
 *   3. trava o saldo (lockOrCreate) e aplica a mudança;
 *   4. grava o movimento com o saldo resultante.
 * Tudo na mesma transação: se qualquer passo falha, nada fica gravado pela metade.
 *
 * Ordem dos locks: quando um método trava mais de um saldo (transferência, compra),
 * trava sempre em ordem crescente de (unidade, ingrediente). Se cada transação
 * travasse na ordem que quisesse, duas transferências cruzadas (A→B e B→A ao mesmo
 * tempo) poderiam esperar uma pela outra para sempre: um deadlock. Com a mesma ordem
 * para todo mundo, a segunda só espera a primeira terminar.
 */
@Service
public class StockService {

    /** Ordem única de lock, usada por todo método que trava mais de um saldo. */
    private static final Comparator<UUID> LOCK_ORDER = Comparator.naturalOrder();

    /** "Sem limite" no filtro de período (veja StockMovementRepository.search). */
    private static final ZonedDateTime NO_START = ZonedDateTime.parse("2000-01-01T00:00:00Z");
    private static final ZonedDateTime NO_END = ZonedDateTime.parse("9999-12-31T00:00:00Z");

    private final StockBalanceRepository balanceRepository;
    private final StockMovementRepository movementRepository;
    private final UnitService unitService;
    private final IngredientService ingredientService;
    private final UserService userService;
    private final ApplicationEventPublisher events;

    public StockService(StockBalanceRepository balanceRepository, StockMovementRepository movementRepository,
            UnitService unitService, IngredientService ingredientService, UserService userService,
            ApplicationEventPublisher events) {
        this.balanceRepository = balanceRepository;
        this.movementRepository = movementRepository;
        this.unitService = unitService;
        this.ingredientService = ingredientService;
        this.userService = userService;
        this.events = events;
    }

    // ---------- consultas (qualquer perfil, nas unidades dele) ----------

    @Transactional(readOnly = true)
    public PageResponse<StockItemResponse> list(CurrentUser user, UUID unitId, String search, UUID categoryId,
            boolean belowMinimum, Pageable pageable) {
        unitService.requireVisible(user, unitId);
        Page<StockRow> rows = balanceRepository.searchStock(unitId, SearchPattern.contains(search), categoryId,
                belowMinimum, pageable);
        return PageResponse.from(rows, StockItemResponse::from);
    }

    @Transactional(readOnly = true)
    public PageResponse<MovementResponse> movements(CurrentUser user, UUID unitId, UUID ingredientId,
            MovementType type, UUID orderId, ZonedDateTime from, ZonedDateTime to, Pageable pageable) {
        unitService.requireVisible(user, unitId);
        Page<StockMovement> page = movementRepository.search(unitId, ingredientId, type, orderId,
                Objects.requireNonNullElse(from, NO_START), Objects.requireNonNullElse(to, NO_END), pageable);
        Names names = namesFor(page.getContent());
        return PageResponse.from(page, movement -> MovementResponse.from(movement, names));
    }

    // ---------- alertas e relatórios (F4); quem chama já resolveu as unidades da pessoa ----------

    /**
     * Saldos em alerta nas unidades informadas (negativos primeiro). Quem decide quais
     * unidades a pessoa enxerga é o módulo alerts, com o UnitService.
     */
    @Transactional(readOnly = true)
    public PageResponse<StockAlertRow> alerts(Collection<UUID> unitIds, Pageable pageable) {
        if (unitIds.isEmpty()) {
            return PageResponse.from(Page.<StockAlertRow>empty(pageable));
        }
        return PageResponse.from(balanceRepository.findAlerts(unitIds, pageable));
    }

    @Transactional(readOnly = true)
    public StockAlertCounts alertCounts(Collection<UUID> unitIds) {
        if (unitIds.isEmpty()) {
            return new StockAlertCounts(0, 0);
        }
        return new StockAlertCounts(balanceRepository.countBelowMinimum(unitIds),
                balanceRepository.countNegative(unitIds));
    }

    /**
     * Somas por ingrediente e tipo de movimento, para os relatórios. O período é
     * [from, to), como em movements().
     */
    @Transactional(readOnly = true)
    public List<MovementTotal> totals(Collection<UUID> unitIds, Set<MovementType> types, ZonedDateTime from,
            ZonedDateTime to) {
        if (unitIds.isEmpty()) {
            return List.of();
        }
        return movementRepository.totalsByIngredient(unitIds, types, from, to);
    }

    // ---------- previsão de compras (F5); quem chama já conferiu o acesso à unidade ----------

    @Transactional(readOnly = true)
    public List<StockLevel> levels(UUID unitId) {
        return balanceRepository.findLevels(unitId);
    }

    /** Quando cada ingrediente foi usado pela primeira vez; quem nunca foi usado fica fora do mapa. */
    @Transactional(readOnly = true)
    public Map<UUID, ZonedDateTime> firstUses(UUID unitId) {
        return movementRepository.firstUses(unitId).stream()
                .collect(Collectors.toMap(FirstUse::ingredientId, FirstUse::usedAt));
    }

    // ---------- operações (admin e gerente; o controller confere o perfil) ----------

    /** Define ou tira (minimum null) o estoque mínimo do ingrediente nesta unidade. */
    @Transactional
    public StockItemResponse defineMinimum(CurrentUser user, UUID unitId, UUID ingredientId, MinimumRequest request) {
        unitService.requireAccess(user, unitId);
        IngredientSummary ingredient = ingredientService.require(ingredientId);
        BigDecimal minimum = minimumInBase(ingredient, request.minimum());
        StockBalance balance = lockOrCreate(unitId, ingredientId);
        MinimumSnapshot before = MinimumSnapshot.of(balance, ingredient);
        balance.defineMinimum(minimum);
        // a auditoria guarda só o mínimo (antes e depois), na medida do ingrediente
        events.publishEvent(new AuditEvent(null, AuditAction.MINIMUM_CHANGED, AuditEntity.STOCK_MINIMUM,
                ingredientId, unitId, ingredient.name(), before, MinimumSnapshot.of(balance, ingredient)));
        // a consulta abaixo enxerga a mudança: o Hibernate grava (flush) antes de rodar JPQL
        // que lê a mesma tabela
        return balanceRepository.findRow(unitId, ingredientId).map(StockItemResponse::from).orElseThrow();
    }

    /** Desperdício (WASTE) ou descarte por validade (SPOILAGE). Não deixa o saldo negativo. */
    @Transactional
    public MovementResponse registerLoss(CurrentUser user, UUID unitId, LossRequest request) {
        if (!request.type().isLoss()) {
            throw new InvalidDataException("Perda é WASTE ou SPOILAGE", "INVALID_MOVEMENT_TYPE");
        }
        unitService.requireAccess(user, unitId);
        IngredientSummary ingredient = ingredientService.require(request.ingredientId());
        BigDecimal amount = positiveInBase(ingredient, request.quantity());
        BalanceChange change = withdraw(lockOrCreate(unitId, ingredient.id()), amount, user.id(), ingredient);
        StockMovement movement = movementRepository.save(StockMovement.loss(change, request.type(), request.reason()));
        return single(movement, ingredient);
    }

    /**
     * Ajuste de inventário: recebe a contagem física e grava a diferença para o saldo do
     * sistema. Contagem igual ao saldo não gera movimento (seria um registro vazio).
     */
    @Transactional
    public MovementResponse adjust(CurrentUser user, UUID unitId, AdjustmentRequest request) {
        unitService.requireAccess(user, unitId);
        IngredientSummary ingredient = ingredientService.require(request.ingredientId());
        BigDecimal counted = ingredient.toBase(request.countedQuantity().toQuantity());
        StockBalance balance = lockOrCreate(unitId, ingredient.id());
        BigDecimal difference = balance.differenceTo(counted);
        if (difference.signum() == 0) {
            throw new BusinessRuleException("A contagem é igual ao saldo do sistema", "NOTHING_TO_ADJUST");
        }
        BalanceChange change = applyChange(balance, difference, user.id());
        StockMovement movement = movementRepository.save(StockMovement.adjustment(change, request.reason()));
        return single(movement, ingredient);
    }

    /**
     * Transferência: dois movimentos ligados pelo mesmo transferId, um em cada unidade,
     * na mesma transação (ou os dois são gravados, ou nenhum). Quem envia precisa ter
     * acesso à origem; o destino é qualquer unidade ativa.
     */
    @Transactional
    public MovementResponse transfer(CurrentUser user, UUID sourceUnitId, TransferRequest request) {
        unitService.requireAccess(user, sourceUnitId);
        UnitSummary destination = unitService.requireActiveSummary(request.destinationUnitId());
        if (destination.id().equals(sourceUnitId)) {
            throw new InvalidDataException("A unidade de destino precisa ser outra", "SAME_UNIT_TRANSFER");
        }
        IngredientSummary ingredient = ingredientService.requireActive(request.ingredientId());
        BigDecimal amount = positiveInBase(ingredient, request.quantity());

        Map<UUID, StockBalance> balances = lockInOrder(Set.of(sourceUnitId, destination.id()), ingredient.id());
        BalanceChange out = withdraw(balances.get(sourceUnitId), amount, user.id(), ingredient);
        BalanceChange in = applyChange(balances.get(destination.id()), amount, user.id());

        UUID transferId = UUID.randomUUID();
        StockMovement sent = movementRepository.save(StockMovement.transfer(out, MovementType.TRANSFER_OUT,
                transferId, destination.id(), request.reason()));
        movementRepository.save(StockMovement.transfer(in, MovementType.TRANSFER_IN, transferId, sourceUnitId,
                request.reason()));
        return single(sent, ingredient);
    }

    /**
     * Entrada das compras recebidas. Chamado só pelo PurchaseService, dentro da transação
     * dele: Propagation.MANDATORY faz o Spring recusar uma chamada sem transação aberta,
     * porque receber a compra e dar entrada no estoque têm de acontecer juntos.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void receivePurchase(UUID unitId, UUID purchaseId, UUID userId, List<PurchaseEntry> entries) {
        entries.stream()
                .sorted(Comparator.comparing(PurchaseEntry::ingredientId, LOCK_ORDER))
                .forEach(entry -> {
                    BalanceChange change = applyChange(lockOrCreate(unitId, entry.ingredientId()),
                            entry.baseQuantity(), userId);
                    movementRepository.save(StockMovement.purchase(change, purchaseId));
                });
    }

    /**
     * Baixa automática de um pedido que foi para o preparo. Chamado só pelo OrderService,
     * dentro da transação dele (Propagation.MANDATORY, como receivePurchase).
     *
     * Aceita saldo negativo (applyAllowingNegative): a pizza está sendo feita de verdade,
     * então recusar a baixa só travaria a venda. O saldo negativo aparece na tela de
     * estoque como "precisa de ajuste" (ADR 013).
     *
     * Os saldos são travados em ordem de ingrediente (LOCK_ORDER): dois pedidos com
     * farinha e mussarela ao mesmo tempo travam os dois na mesma ordem e não se bloqueiam.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void consumeForOrder(UUID unitId, UUID orderId, UUID userId, List<OrderEntry> entries) {
        entries.stream()
                .sorted(Comparator.comparing(OrderEntry::ingredientId, LOCK_ORDER))
                .forEach(entry -> {
                    StockBalance balance = lockOrCreate(unitId, entry.ingredientId());
                    BalanceChange change = applyAllowingNegative(balance, entry.baseQuantity().negate(), userId);
                    movementRepository.save(StockMovement.orderConsumption(change, orderId));
                });
    }

    /**
     * Cancelamento de um pedido que já tinha dado baixa. Lê as baixas gravadas do pedido e
     * devolve exatamente o que saiu, sem recalcular pela ficha técnica: se a ficha mudou
     * entre o preparo e o cancelamento, a conta continua certa.
     *
     * RETURN grava um ORDER_REVERSAL (entrada) por ingrediente. DISCARD grava o
     * ORDER_REVERSAL e logo um WASTE do mesmo tamanho: o saldo fica como estava (a comida
     * foi para o lixo), mas os relatórios passam a contar aquilo como desperdício, e não
     * como consumo de venda. Nada é editado: o histórico só ganha linhas (ADR 012 e 013).
     *
     * Quem chama (OrderService) trava o pedido antes, então o mesmo pedido não é estornado
     * duas vezes.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void reverseOrder(UUID orderId, UUID userId, CanceledOrderStock destination, String reason) {
        movementRepository.findByOrderIdAndType(orderId, MovementType.ORDER_CONSUMPTION).stream()
                .sorted(Comparator.comparing(StockMovement::getIngredientId, LOCK_ORDER))
                .forEach(consumption -> {
                    StockBalance balance = lockOrCreate(consumption.getUnitId(), consumption.getIngredientId());
                    BigDecimal consumed = consumption.getQuantity().negate();
                    BalanceChange back = applyAllowingNegative(balance, consumed, userId);
                    movementRepository.save(StockMovement.orderReversal(back, orderId, reason));
                    if (destination == CanceledOrderStock.RETURN) {
                        return;
                    }
                    BalanceChange discarded = applyAllowingNegative(balance, consumed.negate(), userId);
                    movementRepository.save(StockMovement.orderDiscard(discarded, orderId, reason));
                });
    }

    // ---------- apoio ----------

    /** Os dois passos de StockBalanceRepository: garante a linha e a lê travada. */
    private StockBalance lockOrCreate(UUID unitId, UUID ingredientId) {
        balanceRepository.insertIfMissing(UUID.randomUUID(), unitId, ingredientId);
        return balanceRepository.findForUpdate(unitId, ingredientId).orElseThrow();
    }

    /** Trava o saldo do mesmo ingrediente em várias unidades, sempre na ordem LOCK_ORDER. */
    private Map<UUID, StockBalance> lockInOrder(Set<UUID> unitIds, UUID ingredientId) {
        Map<UUID, StockBalance> locked = new LinkedHashMap<>();
        unitIds.stream().sorted(LOCK_ORDER)
                .forEach(unitId -> locked.put(unitId, lockOrCreate(unitId, ingredientId)));
        return locked;
    }

    private static BalanceChange applyChange(StockBalance balance, BigDecimal delta, UUID userId) {
        BigDecimal after = balance.apply(delta);
        return new BalanceChange(balance.getUnitId(), balance.getIngredientId(), delta, after, userId);
    }

    private static BalanceChange applyAllowingNegative(StockBalance balance, BigDecimal delta, UUID userId) {
        BigDecimal after = balance.applyAllowingNegative(delta);
        return new BalanceChange(balance.getUnitId(), balance.getIngredientId(), delta, after, userId);
    }

    /** Saída: se o saldo não cobre, explica na medida do ingrediente ("há 12 kg"). */
    private static BalanceChange withdraw(StockBalance balance, BigDecimal amount, UUID userId,
            IngredientSummary ingredient) {
        try {
            return applyChange(balance, amount.negate(), userId);
        } catch (InsufficientStockException e) {
            String symbol = ingredient.measureUnit().symbol();
            throw new BusinessRuleException("Saldo insuficiente: há %s %s e a saída pede %s %s".formatted(
                    plain(ingredient.fromBase(e.available())), symbol, plain(ingredient.fromBase(e.requested())),
                    symbol), "INSUFFICIENT_STOCK");
        }
    }

    private static String plain(BigDecimal value) {
        // vírgula decimal, como a pessoa lê na tela
        return value.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private static BigDecimal positiveInBase(IngredientSummary ingredient, QuantityRequest quantity) {
        BigDecimal amount = ingredient.toBase(quantity.toQuantity());
        if (amount.signum() > 0) {
            return amount;
        }
        throw new InvalidDataException("A quantidade precisa ser maior que zero", "INVALID_QUANTITY");
    }

    private static BigDecimal minimumInBase(IngredientSummary ingredient, QuantityRequest minimum) {
        if (minimum == null) {
            return null;
        }
        return ingredient.toBase(minimum.toQuantity());
    }

    private MovementResponse single(StockMovement movement, IngredientSummary ingredient) {
        Names names = new Names(Map.of(ingredient.id(), ingredient),
                userService.summaries(Set.of(movement.getCreatedBy())),
                unitService.summaries(idsOf(Stream.of(movement), StockMovement::getCounterpartUnitId)));
        return MovementResponse.from(movement, names);
    }

    /** Uma consulta por tipo de nome para a página toda, em vez de três por movimento. */
    private Names namesFor(List<StockMovement> movements) {
        return new Names(
                ingredientService.summaries(idsOf(movements.stream(), StockMovement::getIngredientId)),
                userService.summaries(idsOf(movements.stream(), StockMovement::getCreatedBy)),
                unitService.summaries(idsOf(movements.stream(), StockMovement::getCounterpartUnitId)));
    }

    private static Collection<UUID> idsOf(Stream<StockMovement> movements,
            Function<StockMovement, UUID> getter) {
        return movements.map(getter).filter(Objects::nonNull).collect(Collectors.toCollection(HashSet::new));
    }
}
