package br.com.easyinventory.purchases;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.Collection;
import java.util.HashSet;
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
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.catalog.CatalogRef;
import br.com.easyinventory.catalog.IngredientService;
import br.com.easyinventory.catalog.IngredientSummary;
import br.com.easyinventory.catalog.SupplierService;
import br.com.easyinventory.purchases.Purchase.ItemData;
import br.com.easyinventory.purchases.Purchase.PurchaseData;
import br.com.easyinventory.purchases.PurchaseResponse.Names;
import br.com.easyinventory.shared.api.PageResponse;
import br.com.easyinventory.shared.audit.AuditAction;
import br.com.easyinventory.shared.audit.AuditEntity;
import br.com.easyinventory.shared.audit.AuditEvent;
import br.com.easyinventory.shared.domain.Money;
import br.com.easyinventory.shared.error.InvalidDataException;
import br.com.easyinventory.shared.error.NotFoundException;
import br.com.easyinventory.shared.security.CurrentUser;
import br.com.easyinventory.stock.PurchaseEntry;
import br.com.easyinventory.stock.StockService;
import br.com.easyinventory.units.UnitService;
import br.com.easyinventory.users.UserService;

/**
 * Regras de compras: criar, editar e cancelar enquanto pendente, e receber (que dá
 * entrada no estoque).
 *
 * Escopo por unidade: o gerente só vê e mexe em compras das unidades dele. Compra de
 * outra unidade responde 404, como a própria unidade (não revela que existe).
 *
 * Ingrediente e fornecedor escolhidos precisam estar ativos. Ao editar, manter os que já
 * estavam na compra é permitido mesmo se foram desativados depois (mesma regra dos
 * ingredientes na F1).
 */
@Service
public class PurchaseService {

    private final PurchaseRepository purchaseRepository;
    private final UnitService unitService;
    private final SupplierService supplierService;
    private final IngredientService ingredientService;
    private final UserService userService;
    private final StockService stockService;
    private final ApplicationEventPublisher events;

    public PurchaseService(PurchaseRepository purchaseRepository, UnitService unitService,
            SupplierService supplierService, IngredientService ingredientService, UserService userService,
            StockService stockService, ApplicationEventPublisher events) {
        this.purchaseRepository = purchaseRepository;
        this.unitService = unitService;
        this.supplierService = supplierService;
        this.ingredientService = ingredientService;
        this.userService = userService;
        this.stockService = stockService;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public PageResponse<PurchaseResponse> list(CurrentUser user, UUID unitId, PurchaseStatus status, UUID supplierId,
            Pageable pageable) {
        if (unitId != null) {
            unitService.requireVisible(user, unitId);
        }
        Page<Purchase> page = search(user, unitId, status, supplierId, pageable);
        Names names = namesFor(page.getContent());
        return PageResponse.from(page, purchase -> PurchaseResponse.from(purchase, names));
    }

    @Transactional(readOnly = true)
    public PurchaseResponse get(CurrentUser user, UUID id) {
        Purchase purchase = purchaseRepository.findById(id)
                .filter(found -> user.canAccessUnit(found.getUnitId()))
                .orElseThrow(PurchaseService::notFound);
        return toResponse(purchase);
    }

    @Transactional
    public PurchaseResponse create(CurrentUser user, CreatePurchaseRequest request) {
        unitService.requireAccess(user, request.unitId());
        supplierService.requireActiveRef(request.supplierId());
        PurchaseData data = new PurchaseData(request.supplierId(), request.notes(),
                itemsOf(request.items(), Set.of()));
        PurchaseResponse created = toResponse(purchaseRepository.save(Purchase.create(request.unitId(), data,
                user.id())));
        events.publishEvent(AuditEvent.created(AuditEntity.PURCHASE, created.id(), labelOf(created), created)
                .inUnit(created.unit().id()));
        return created;
    }

    @Transactional
    public PurchaseResponse update(CurrentUser user, UUID id, UpdatePurchaseRequest request) {
        Purchase purchase = lockForChange(user, id);
        PurchaseResponse before = toResponse(purchase);
        if (!purchase.getSupplierId().equals(request.supplierId())) {
            supplierService.requireActiveRef(request.supplierId());
        }
        Set<UUID> alreadyInPurchase = purchase.getItems().stream().map(PurchaseItem::getIngredientId)
                .collect(Collectors.toSet());
        purchase.update(new PurchaseData(request.supplierId(), request.notes(),
                itemsOf(request.items(), alreadyInPurchase)));
        PurchaseResponse after = toResponse(purchase);
        events.publishEvent(AuditEvent.updated(AuditEntity.PURCHASE, id, labelOf(after), before, after)
                .inUnit(after.unit().id()));
        return after;
    }

    /**
     * Recebe a compra inteira: muda o status e dá entrada de cada item no estoque, tudo na
     * mesma transação. Se a entrada de um item falhar, a compra continua PENDING.
     */
    @Transactional
    public PurchaseResponse receive(CurrentUser user, UUID id) {
        Purchase purchase = lockForChange(user, id);
        purchase.receive(user.id());
        List<PurchaseEntry> entries = purchase.getItems().stream()
                .map(item -> new PurchaseEntry(item.getIngredientId(), item.getQuantity()))
                .toList();
        stockService.receivePurchase(purchase.getUnitId(), purchase.getId(), user.id(), entries);
        return closed(purchase, AuditAction.RECEIVED);
    }

    @Transactional
    public PurchaseResponse cancel(CurrentUser user, UUID id) {
        Purchase purchase = lockForChange(user, id);
        purchase.cancel(user.id());
        return closed(purchase, AuditAction.CANCELED);
    }

    /** Recebida ou cancelada: a auditoria só registra o fato, o resto já está na compra. */
    private PurchaseResponse closed(Purchase purchase, AuditAction action) {
        PurchaseResponse response = toResponse(purchase);
        events.publishEvent(AuditEvent.of(action, AuditEntity.PURCHASE, purchase.getId(), labelOf(response))
                .inUnit(purchase.getUnitId()));
        return response;
    }

    /** Compra não tem nome: na auditoria ela aparece pelo fornecedor e pelo total ("Laticínios Sul, R$ 350,00"). */
    private static String labelOf(PurchaseResponse purchase) {
        return "%s, R$ %d,%02d".formatted(purchase.supplier().name(), purchase.totalCents() / 100,
                purchase.totalCents() % 100);
    }

    // ---------- usado pelos módulos reports e forecast ----------

    /**
     * Custo médio ponderado de cada ingrediente, com as compras recebidas antes de until
     * (o fim do período do relatório). Ingrediente que nunca foi comprado fica fora do
     * mapa: o relatório mostra "sem custo", em vez de inventar um zero.
     */
    @Transactional(readOnly = true)
    public Map<UUID, AverageCost> averageCosts(Collection<UUID> ingredientIds, ZonedDateTime until) {
        if (ingredientIds.isEmpty()) {
            return Map.of();
        }
        return purchaseRepository.costTotals(ingredientIds, until).stream()
                .collect(Collectors.toMap(PurchaseRepository.CostTotals::getIngredientId,
                        row -> new AverageCost(row.getTotalCents(), row.getQuantity())));
    }

    /**
     * O que a unidade já comprou e ainda não chegou, por ingrediente na medida base. A
     * previsão desconta isso para não sugerir a mesma compra duas vezes.
     */
    @Transactional(readOnly = true)
    public Map<UUID, BigDecimal> pendingQuantities(UUID unitId) {
        return purchaseRepository.pendingQuantities(unitId).stream()
                .collect(Collectors.toMap(PendingQuantity::ingredientId, PendingQuantity::quantity));
    }

    // ---------- apoio ----------

    private Page<Purchase> search(CurrentUser user, UUID unitId, PurchaseStatus status, UUID supplierId,
            Pageable pageable) {
        if (user.isAdmin()) {
            return purchaseRepository.search(unitId, status, supplierId, pageable);
        }
        return purchaseRepository.searchWithin(user.unitIds(), unitId, status, supplierId, pageable);
    }

    /**
     * Trava a compra e confere o acesso à unidade dela. A unidade precisa estar ativa
     * (requireAccess): loja desativada não recebe mercadoria.
     */
    private Purchase lockForChange(CurrentUser user, UUID id) {
        Purchase purchase = purchaseRepository.findForUpdate(id)
                .filter(found -> user.canAccessUnit(found.getUnitId()))
                .orElseThrow(PurchaseService::notFound);
        unitService.requireAccess(user, purchase.getUnitId());
        return purchase;
    }

    /**
     * Confere e converte os itens: ingrediente ativo (ou já presente na compra), quantidade
     * positiva e na mesma grandeza do ingrediente, convertida para a medida base.
     */
    private List<ItemData> itemsOf(List<PurchaseItemRequest> requests, Set<UUID> keepEvenIfInactive) {
        return requests.stream().map(request -> {
            IngredientSummary ingredient = ingredientFor(request.ingredientId(), keepEvenIfInactive);
            BigDecimal amount = ingredient.toBase(request.quantity().toQuantity());
            if (amount.signum() <= 0) {
                throw new InvalidDataException("A quantidade precisa ser maior que zero", "INVALID_QUANTITY");
            }
            return new ItemData(ingredient.id(), amount, Money.ofCents(request.totalCents()));
        }).toList();
    }

    private IngredientSummary ingredientFor(UUID ingredientId, Set<UUID> keepEvenIfInactive) {
        if (keepEvenIfInactive.contains(ingredientId)) {
            return ingredientService.require(ingredientId);
        }
        return ingredientService.requireActive(ingredientId);
    }

    private PurchaseResponse toResponse(Purchase purchase) {
        return PurchaseResponse.from(purchase, namesFor(List.of(purchase)));
    }

    /** Uma consulta por tipo de nome para a página toda. */
    private Names namesFor(List<Purchase> purchases) {
        Set<UUID> userIds = purchases.stream()
                .flatMap(purchase -> Stream.of(purchase.getCreatedBy(), purchase.getClosedBy()))
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(HashSet::new));
        Set<UUID> ingredientIds = purchases.stream()
                .flatMap(purchase -> purchase.getItems().stream())
                .map(PurchaseItem::getIngredientId)
                .collect(Collectors.toCollection(HashSet::new));
        Map<UUID, CatalogRef> suppliers = supplierService.refs(idsOf(purchases, Purchase::getSupplierId));
        return new Names(unitService.summaries(idsOf(purchases, Purchase::getUnitId)), suppliers,
                userService.summaries(userIds), ingredientService.summaries(ingredientIds));
    }

    private static Collection<UUID> idsOf(List<Purchase> purchases, Function<Purchase, UUID> getter) {
        return purchases.stream().map(getter).collect(Collectors.toCollection(HashSet::new));
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Compra não encontrada", "PURCHASE_NOT_FOUND");
    }
}
