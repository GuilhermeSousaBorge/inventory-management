package br.com.easyinventory.forecast;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.catalog.CatalogRef;
import br.com.easyinventory.catalog.IngredientService;
import br.com.easyinventory.catalog.IngredientSummary;
import br.com.easyinventory.forecast.PurchaseForecastResponse.ForecastLine;
import br.com.easyinventory.purchases.AverageCost;
import br.com.easyinventory.purchases.PurchaseService;
import br.com.easyinventory.shared.error.InvalidDataException;
import br.com.easyinventory.shared.security.CurrentUser;
import br.com.easyinventory.shared.time.DateRange;
import br.com.easyinventory.stock.MovementTotal;
import br.com.easyinventory.stock.MovementType;
import br.com.easyinventory.stock.StockLevel;
import br.com.easyinventory.stock.StockService;
import br.com.easyinventory.units.UnitService;

/**
 * Previsão de compras de uma unidade (RF08, decisões da F5).
 *
 * Como os relatórios da F4, nada é guardado: a previsão é calculada na hora. Este service
 * só junta as peças de cada módulo (uso, saldo, compras pendentes, custo); a fórmula mora
 * em PurchaseSuggestion.
 *
 * O que conta como uso: baixa dos pedidos menos estornos, mais o desperdício no preparo.
 * O descarte por validade (SPOILAGE) fica de fora: jogar comida fora por vencer é sinal de
 * que se comprou demais, e somar isso faria comprar mais ainda.
 */
@Service
public class ForecastService {

    static final int MAX_DAYS = 60;

    private static final Set<MovementType> USAGE = Set.of(MovementType.ORDER_CONSUMPTION,
            MovementType.ORDER_REVERSAL, MovementType.WASTE);

    private final StockService stockService;
    private final PurchaseService purchaseService;
    private final IngredientService ingredientService;
    private final UnitService unitService;
    private final Clock clock;

    public ForecastService(StockService stockService, PurchaseService purchaseService,
            IngredientService ingredientService, UnitService unitService, Clock clock) {
        this.stockService = stockService;
        this.purchaseService = purchaseService;
        this.ingredientService = ingredientService;
        this.unitService = unitService;
        this.clock = clock;
    }

    /**
     * O histórico termina ontem: hoje ainda não acabou, e contá-lo como um dia inteiro
     * puxaria a média para baixo (de manhã, quase nada foi vendido).
     */
    @Transactional(readOnly = true)
    public PurchaseForecastResponse forecast(CurrentUser user, UUID unitId, int days) {
        requireValidDays(days);
        unitService.requireAccess(user, unitId);
        LocalDate yesterday = LocalDate.now(clock).minusDays(1);
        DateRange history = new DateRange(yesterday.minusDays(PurchaseSuggestion.HISTORY_DAYS - 1L), yesterday,
                clock.getZone());

        List<StockLevel> levels = stockService.levels(unitId);
        Sources sources = load(unitId, history, levels.stream().map(StockLevel::ingredientId).toList());
        List<ForecastLine> lines = levels.stream()
                // desativado não se repõe (nem pode entrar numa compra)
                .filter(level -> sources.ingredients().get(level.ingredientId()).active())
                .map(level -> toLine(level, sources, history, days))
                .sorted(Comparator.comparing(line -> line.ingredient().name(), String.CASE_INSENSITIVE_ORDER))
                .toList();
        return new PurchaseForecastResponse(unitService.summaries(Set.of(unitId)).get(unitId), days,
                history.from(), history.to(), lines);
    }

    // ---------- apoio ----------

    private static void requireValidDays(int days) {
        if (days >= 1 && days <= MAX_DAYS) {
            return;
        }
        throw new InvalidDataException("Os dias a cobrir vão de 1 a %d".formatted(MAX_DAYS),
                "INVALID_FORECAST_DAYS");
    }

    /** Uma consulta por assunto para a unidade inteira, e não uma por ingrediente. */
    private Sources load(UUID unitId, DateRange history, Collection<UUID> ingredientIds) {
        return new Sources(ingredientService.summaries(ingredientIds),
                ingredientService.activeDefaultSuppliers(ingredientIds),
                usedByIngredient(stockService.totals(Set.of(unitId), USAGE, history.start(), history.end())),
                stockService.firstUses(unitId),
                purchaseService.pendingQuantities(unitId),
                purchaseService.averageCosts(ingredientIds, ZonedDateTime.now(clock)));
    }

    /** Saídas estão gravadas com sinal negativo; trocando o sinal, o uso fica positivo. */
    private static Map<UUID, BigDecimal> usedByIngredient(List<MovementTotal> totals) {
        Map<UUID, BigDecimal> used = new HashMap<>();
        totals.forEach(total -> used.merge(total.ingredientId(), total.quantity().negate(), BigDecimal::add));
        return used;
    }

    private static ForecastLine toLine(StockLevel level, Sources sources, DateRange history, int days) {
        UUID id = level.ingredientId();
        IngredientSummary ingredient = sources.ingredients().get(id);
        BigDecimal pending = sources.pending().getOrDefault(id, BigDecimal.ZERO);
        PurchaseSuggestion suggestion = new PurchaseSuggestion(sources.used().getOrDefault(id, BigDecimal.ZERO),
                historyDays(sources.firstUses().get(id), history), level.quantity(),
                Objects.requireNonNullElse(level.minimumQuantity(), BigDecimal.ZERO), pending);

        BigDecimal average = null;
        BigDecimal suggested = null;
        Long cost = null;
        if (suggestion.hasEnoughHistory()) {
            BigDecimal quantity = suggestion.quantityFor(days);
            average = ingredient.fromBase(suggestion.dailyAverage());
            suggested = ingredient.fromBase(quantity);
            cost = costOf(sources.costs().get(id), quantity);
        }
        return new ForecastLine(new CatalogRef(id, ingredient.name()), sources.suppliers().get(id),
                ingredient.measureUnit(), suggestion.historyDays(), average, ingredient.fromBase(level.quantity()),
                level.quantity().signum() < 0, minimumOf(level, ingredient), ingredient.fromBase(pending), suggested,
                cost);
    }

    /**
     * Quantos dias do histórico valem para este ingrediente: os 28, ou menos se ele começou
     * a ser usado no meio do período. Sem isso, um ingrediente que entrou no cardápio há 10
     * dias teria o uso dividido por 28 e a sugestão sairia baixa demais.
     */
    private static int historyDays(ZonedDateTime firstUse, DateRange history) {
        if (firstUse == null) {
            return 0;
        }
        // o banco devolve o instante em UTC; o dia que vale é o do fuso da pizzaria
        LocalDate firstDay = firstUse.withZoneSameInstant(history.zone()).toLocalDate();
        long sinceFirstUse = ChronoUnit.DAYS.between(firstDay, history.to()) + 1;
        // usado hoje pela primeira vez: ainda não há nenhum dia completo
        return (int) Math.clamp(sinceFirstUse, 0, PurchaseSuggestion.HISTORY_DAYS);
    }

    private static BigDecimal minimumOf(StockLevel level, IngredientSummary ingredient) {
        if (level.minimumQuantity() == null) {
            return null;
        }
        return ingredient.fromBase(level.minimumQuantity());
    }

    private static Long costOf(AverageCost cost, BigDecimal quantity) {
        if (cost == null) {
            return null;
        }
        return cost.costOf(quantity).cents();
    }

    /** Tudo o que a conta precisa, por id de ingrediente. */
    private record Sources(Map<UUID, IngredientSummary> ingredients, Map<UUID, CatalogRef> suppliers,
            Map<UUID, BigDecimal> used, Map<UUID, ZonedDateTime> firstUses, Map<UUID, BigDecimal> pending,
            Map<UUID, AverageCost> costs) {
    }
}
