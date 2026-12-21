package br.com.easyinventory.reports;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.catalog.CatalogRef;
import br.com.easyinventory.catalog.IngredientService;
import br.com.easyinventory.catalog.IngredientSummary;
import br.com.easyinventory.orders.OrderService;
import br.com.easyinventory.orders.SalesTotals;
import br.com.easyinventory.purchases.AverageCost;
import br.com.easyinventory.purchases.PurchaseService;
import br.com.easyinventory.shared.security.CurrentUser;
import br.com.easyinventory.shared.time.DateRange;
import br.com.easyinventory.stock.MovementTotal;
import br.com.easyinventory.stock.MovementType;
import br.com.easyinventory.stock.StockService;
import br.com.easyinventory.units.UnitService;
import br.com.easyinventory.units.UnitSummary;

/**
 * Relatórios de consumo, perdas e vendas (RF06, decisões da F4).
 *
 * Nada aqui é guardado: cada relatório é calculado na hora a partir dos movimentos, das
 * compras e dos pedidos. Os outros módulos fazem as somas no banco (uma linha por
 * ingrediente ou variação) e este junta as peças: nomes, conversão de medida e custo.
 *
 * Custo: média ponderada das compras recebidas até o fim do período, somando todas as
 * unidades (PurchaseService.averageCosts). Ingrediente nunca comprado fica sem custo
 * (null), e o relatório avisa que o total está incompleto, em vez de somar um zero que
 * pareceria "de graça".
 *
 * Alcance: admin e gerente (o controller confere o perfil). Sem unidade escolhida, soma
 * todas as que a pessoa enxerga; com unidade, ela precisa estar no alcance (senão 404).
 *
 * Os relatórios não são paginados: a lista tem no máximo uma linha por ingrediente ou
 * variação do cardápio, e os totais precisam da lista inteira.
 */
@Service
public class ReportService {

    private static final Set<MovementType> CONSUMPTION = Set.of(MovementType.ORDER_CONSUMPTION,
            MovementType.ORDER_REVERSAL);
    private static final Set<MovementType> LOSSES = Set.of(MovementType.WASTE, MovementType.SPOILAGE);

    private final StockService stockService;
    private final PurchaseService purchaseService;
    private final OrderService orderService;
    private final IngredientService ingredientService;
    private final UnitService unitService;
    private final Clock clock;

    public ReportService(StockService stockService, PurchaseService purchaseService, OrderService orderService,
            IngredientService ingredientService, UnitService unitService, Clock clock) {
        this.stockService = stockService;
        this.purchaseService = purchaseService;
        this.orderService = orderService;
        this.ingredientService = ingredientService;
        this.unitService = unitService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ConsumptionReport consumption(CurrentUser user, UUID unitId, LocalDate from, LocalDate to) {
        DateRange period = DateRange.of(from, to, clock);
        // as somas vêm com sinal: baixa negativa, estorno positivo. Consumo = -(baixa + estorno)
        Map<UUID, BigDecimal> consumed = netByIngredient(stockService.totals(scope(user, unitId), CONSUMPTION,
                period.start(), period.end()));
        Pricing pricing = pricingFor(consumed.keySet(), period);

        List<ConsumptionReport.ConsumptionLine> lines = consumed.entrySet().stream()
                .map(entry -> {
                    IngredientSummary ingredient = pricing.ingredient(entry.getKey());
                    return new ConsumptionReport.ConsumptionLine(new CatalogRef(ingredient.id(), ingredient.name()),
                            ingredient.measureUnit(), ingredient.fromBase(entry.getValue()),
                            pricing.costOf(entry.getKey(), entry.getValue()));
                })
                .sorted(Comparator.comparing(ConsumptionReport.ConsumptionLine::costCents,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(line -> line.ingredient().name()))
                .toList();
        long total = lines.stream().map(ConsumptionReport.ConsumptionLine::costCents).filter(Objects::nonNull)
                .mapToLong(Long::longValue).sum();
        boolean missing = lines.stream().anyMatch(line -> line.costCents() == null);
        return new ConsumptionReport(period.from(), period.to(), unitOf(unitId), total, missing, lines);
    }

    @Transactional(readOnly = true)
    public LossReport losses(CurrentUser user, UUID unitId, LocalDate from, LocalDate to) {
        DateRange period = DateRange.of(from, to, clock);
        List<MovementTotal> totals = stockService.totals(scope(user, unitId), LOSSES, period.start(), period.end());
        Map<UUID, BigDecimal> waste = netByIngredient(ofType(totals, MovementType.WASTE));
        Map<UUID, BigDecimal> spoilage = netByIngredient(ofType(totals, MovementType.SPOILAGE));
        Set<UUID> ingredientIds = totals.stream().map(MovementTotal::ingredientId).collect(Collectors.toSet());
        Pricing pricing = pricingFor(ingredientIds, period);

        List<LossReport.LossLine> lines = ingredientIds.stream()
                .map(id -> {
                    IngredientSummary ingredient = pricing.ingredient(id);
                    BigDecimal wasted = waste.getOrDefault(id, BigDecimal.ZERO);
                    BigDecimal spoiled = spoilage.getOrDefault(id, BigDecimal.ZERO);
                    return new LossReport.LossLine(new CatalogRef(id, ingredient.name()), ingredient.measureUnit(),
                            ingredient.fromBase(wasted), ingredient.fromBase(spoiled), pricing.costOf(id, wasted),
                            pricing.costOf(id, spoiled));
                })
                .sorted(Comparator.comparing(ReportService::lossCost, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(line -> line.ingredient().name()))
                .toList();
        return new LossReport(period.from(), period.to(), unitOf(unitId),
                sum(lines.stream().map(LossReport.LossLine::wasteCostCents).toList()),
                sum(lines.stream().map(LossReport.LossLine::spoilageCostCents).toList()),
                lines.stream().anyMatch(line -> lossCost(line) == null), lines);
    }

    @Transactional(readOnly = true)
    public SalesReport sales(CurrentUser user, UUID unitId, LocalDate from, LocalDate to) {
        DateRange period = DateRange.of(from, to, clock);
        SalesTotals totals = orderService.sales(scope(user, unitId), period.start(), period.end());
        List<SalesReport.SalesLine> lines = totals.variants().stream()
                .map(sale -> new SalesReport.SalesLine(sale.variantId(), sale.productName(), sale.variantName(),
                        sale.quantity(), sale.revenueCents()))
                .sorted(Comparator.comparingLong(SalesReport.SalesLine::revenueCents).reversed()
                        .thenComparing(SalesReport.SalesLine::productName)
                        .thenComparing(SalesReport.SalesLine::variantName))
                .toList();
        long revenue = lines.stream().mapToLong(SalesReport.SalesLine::revenueCents).sum();
        return new SalesReport(period.from(), period.to(), unitOf(unitId), totals.completedOrders(), revenue,
                averageTicket(revenue, totals.completedOrders()), lines);
    }

    // ---------- apoio ----------

    /**
     * Unidades somadas no relatório. Com unitId, requireVisible: o admin consulta também
     * unidade desativada (o histórico dela continua valendo); os demais, só as suas ativas.
     */
    private Set<UUID> scope(CurrentUser user, UUID unitId) {
        if (unitId == null) {
            return unitService.idsVisibleTo(user);
        }
        unitService.requireVisible(user, unitId);
        return Set.of(unitId);
    }

    private UnitSummary unitOf(UUID unitId) {
        if (unitId == null) {
            return null;
        }
        return unitService.summaries(Set.of(unitId)).get(unitId);
    }

    /**
     * Junta as somas de cada ingrediente e troca o sinal (saída gravada como negativa vira
     * quantidade positiva). Ingrediente que zerou (consumiu e estornou tudo) sai da lista.
     */
    private static Map<UUID, BigDecimal> netByIngredient(List<MovementTotal> totals) {
        Map<UUID, BigDecimal> net = new HashMap<>();
        totals.forEach(total -> net.merge(total.ingredientId(), total.quantity().negate(), BigDecimal::add));
        net.values().removeIf(quantity -> quantity.signum() == 0);
        return net;
    }

    private static List<MovementTotal> ofType(List<MovementTotal> totals, MovementType type) {
        return totals.stream().filter(total -> total.type() == type).toList();
    }

    private Pricing pricingFor(Set<UUID> ingredientIds, DateRange period) {
        return new Pricing(ingredientService.summaries(ingredientIds),
                purchaseService.averageCosts(ingredientIds, period.end()));
    }

    /** Custo total de uma linha de perdas, para ordenar; null se faltar o custo. */
    private static Long lossCost(LossReport.LossLine line) {
        if (line.wasteCostCents() == null || line.spoilageCostCents() == null) {
            return null;
        }
        return line.wasteCostCents() + line.spoilageCostCents();
    }

    private static long sum(List<Long> cents) {
        return cents.stream().filter(Objects::nonNull).mapToLong(Long::longValue).sum();
    }

    private static long averageTicket(long revenueCents, long orders) {
        if (orders == 0) {
            return 0;
        }
        return BigDecimal.valueOf(revenueCents).divide(BigDecimal.valueOf(orders), 0, RoundingMode.HALF_UP)
                .longValueExact();
    }

    /** Nomes, medidas e custos médios dos ingredientes de um relatório, carregados de uma vez. */
    private record Pricing(Map<UUID, IngredientSummary> ingredients, Map<UUID, AverageCost> costs) {

        IngredientSummary ingredient(UUID id) {
            return ingredients.get(id);
        }

        /** Custo em centavos de uma quantidade na base; null sem compra. Zero perdido custa zero. */
        Long costOf(UUID id, BigDecimal baseAmount) {
            if (baseAmount.signum() == 0) {
                return 0L;
            }
            AverageCost cost = costs.get(id);
            if (cost == null) {
                return null;
            }
            return cost.costOf(baseAmount).cents();
        }
    }
}
