package br.com.easyinventory.orders;

import static br.com.easyinventory.MenuFixtures.line;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;

import br.com.easyinventory.CatalogFixtures;
import br.com.easyinventory.IntegrationTest;
import br.com.easyinventory.MenuFixtures;
import br.com.easyinventory.TestData;
import br.com.easyinventory.shared.api.QuantityRequest;
import br.com.easyinventory.shared.domain.MeasureUnit;
import br.com.easyinventory.shared.error.BusinessRuleException;
import br.com.easyinventory.shared.security.CurrentUser;
import br.com.easyinventory.shared.security.Role;
import br.com.easyinventory.stock.AdjustmentRequest;
import br.com.easyinventory.stock.MovementType;
import br.com.easyinventory.stock.StockService;

/**
 * Prova os locks dos pedidos, como o StockConcurrencyTest prova os do estoque:
 * - vários cliques em "Preparar" no mesmo pedido dão baixa uma vez só (lock no pedido);
 * - vários pedidos com os mesmos ingredientes preparados juntos não fazem deadlock e
 *   baixam tudo (lock nos saldos, sempre na mesma ordem).
 *
 * Sem @Transactional, de propósito: cada chamada precisa da própria transação commitada.
 */
@IntegrationTest
class OrderConcurrencyTest {

    private static final int THREADS = 8;

    @Autowired
    private OrderService orderService;

    @Autowired
    private StockService stockService;

    @Autowired
    private TestData testData;

    @Autowired
    private CatalogFixtures catalog;

    @Autowired
    private MenuFixtures menu;

    @Test
    void cliquesSimultaneosEmPrepararDaoBaixaUmaVezSo() throws Exception {
        UUID unit = testData.unit("Concorrência").getId();
        CurrentUser user = admin();
        UUID flour = catalog.ingredient("Farinha", MeasureUnit.G).getId();
        UUID pizza = menu.variant("Margherita", 5000, line(flour, "300"));
        stockService.adjust(user, unit, new AdjustmentRequest(flour, grams("1000"), "contagem"));
        UUID orderId = orderService.create(user, newOrder(unit, pizza)).id();

        List<Boolean> results = runTogether(i -> () -> succeeded(() -> orderService.start(user, orderId)));

        assertThat(results).filteredOn(ok -> ok).hasSize(1);
        assertThat(consumptions(user, unit, flour)).isEqualTo(1);
    }

    @Test
    void pedidosSimultaneosComOsMesmosIngredientesNaoTravam() throws Exception {
        UUID unit = testData.unit("Concorrência").getId();
        CurrentUser user = admin();
        UUID flour = catalog.ingredient("Farinha", MeasureUnit.G).getId();
        UUID cheese = catalog.ingredient("Mussarela", MeasureUnit.G).getId();
        UUID pizza = menu.variant("Margherita", 5000, line(flour, "300"), line(cheese, "200"));
        stockService.adjust(user, unit, new AdjustmentRequest(flour, grams("1000"), "contagem"));
        List<UUID> orders = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            orders.add(orderService.create(user, newOrder(unit, pizza)).id());
        }

        List<Boolean> results = runTogether(i -> () -> succeeded(() -> orderService.start(user, orders.get(i))));

        // todos passam (consumo aceita saldo negativo) e nenhum some: 1000 - 8 x 300 = -1400
        assertThat(results).containsOnly(true);
        BigDecimal flourLeft = stockService.list(user, unit, null, null, false, PageRequest.of(0, 100))
                .content().stream().filter(row -> row.ingredient().id().equals(flour)).findFirst().orElseThrow()
                .quantity();
        assertThat(flourLeft).isEqualByComparingTo("-1400");
    }

    private long consumptions(CurrentUser user, UUID unit, UUID ingredient) {
        return stockService.movements(user, unit, ingredient, MovementType.ORDER_CONSUMPTION, null, null, null,
                PageRequest.of(0, 100)).totalElements();
    }

    private static CreateOrderRequest newOrder(UUID unit, UUID variant) {
        return new CreateOrderRequest(unit, null, List.of(new OrderItemRequest(variant, 1)));
    }

    /** Solta todas as threads juntas (o latch) e espera todas terminarem. */
    private static List<Boolean> runTogether(IntFunction<Callable<Boolean>> task)
            throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            Callable<Boolean> work = task.apply(i);
            futures.add(pool.submit(() -> {
                start.await();
                return work.call();
            }));
        }
        start.countDown();
        List<Boolean> results = new ArrayList<>();
        for (Future<Boolean> future : futures) {
            results.add(future.get());
        }
        pool.shutdown();
        return results;
    }

    private static boolean succeeded(Runnable action) {
        try {
            action.run();
            return true;
        } catch (BusinessRuleException e) {
            return false;
        }
    }

    private CurrentUser admin() {
        return new CurrentUser(testData.admin("dono-" + UUID.randomUUID() + "@pizzaria.com").getId(), Role.ADMIN,
                Set.of());
    }

    private static QuantityRequest grams(String amount) {
        return new QuantityRequest(new BigDecimal(amount), MeasureUnit.G);
    }
}
