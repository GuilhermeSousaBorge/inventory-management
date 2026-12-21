package br.com.easyinventory.stock;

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

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import br.com.easyinventory.CatalogFixtures;
import br.com.easyinventory.IntegrationTest;
import br.com.easyinventory.TestData;
import br.com.easyinventory.shared.api.QuantityRequest;
import br.com.easyinventory.shared.domain.MeasureUnit;
import br.com.easyinventory.shared.error.BusinessRuleException;
import br.com.easyinventory.shared.security.CurrentUser;
import br.com.easyinventory.shared.security.Role;

/**
 * Prova que o lock pessimista funciona: várias saídas ao mesmo tempo nunca deixam o
 * saldo negativo, e transferências cruzadas (A→B e B→A juntas) não travam em deadlock.
 *
 * Sem @Transactional de propósito: cada chamada precisa da própria transação, commitada
 * de verdade, senão o teste não teria concorrência nenhuma. Por isso os dados usam nomes
 * únicos (TestData e CatalogFixtures já cuidam disso).
 */
@IntegrationTest
class StockConcurrencyTest {

    private static final int THREADS = 8;

    @Autowired
    private StockService stockService;

    @Autowired
    private TestData testData;

    @Autowired
    private CatalogFixtures catalog;

    @Test
    void saidasSimultaneasNaoDeixamSaldoNegativo() throws Exception {
        UUID unit = testData.unit("Concorrência").getId();
        CurrentUser admin = adminUser();
        UUID cheese = catalog.ingredient("Mussarela", MeasureUnit.KG).getId();
        stockService.adjust(admin, unit, new AdjustmentRequest(cheese, kg("3"), "contagem"));

        // 8 pedidos de 1 kg para 3 kg de saldo: exatamente 3 passam
        List<Callable<Boolean>> tasks = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            tasks.add(() -> {
                try {
                    stockService.registerLoss(admin, unit,
                            new LossRequest(cheese, MovementType.WASTE, kg("1"), null));
                    return true;
                } catch (BusinessRuleException insufficient) {
                    return false;
                }
            });
        }

        long succeeded = runTogether(tasks).stream().filter(Boolean::booleanValue).count();

        assertThat(succeeded).isEqualTo(3);
        assertThat(balance(admin, unit, cheese)).isEqualByComparingTo("0");
    }

    @Test
    void transferenciasCruzadasNaoTravam() throws Exception {
        UUID a = testData.unit("Loja A").getId();
        UUID b = testData.unit("Loja B").getId();
        CurrentUser admin = adminUser();
        UUID flour = catalog.ingredient("Farinha", MeasureUnit.KG).getId();
        stockService.adjust(admin, a, new AdjustmentRequest(flour, kg("100"), "contagem"));
        stockService.adjust(admin, b, new AdjustmentRequest(flour, kg("100"), "contagem"));

        List<Callable<Boolean>> tasks = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            UUID from = i % 2 == 0 ? a : b;
            UUID to = i % 2 == 0 ? b : a;
            tasks.add(() -> {
                stockService.transfer(admin, from, new TransferRequest(flour, to, kg("1"), null));
                return true;
            });
        }

        // se houvesse deadlock, o Postgres abortaria uma das transações e get() lançaria erro
        assertThat(runTogether(tasks)).hasSize(THREADS).containsOnly(true);
        assertThat(balance(admin, a, flour)).isEqualByComparingTo("100");
        assertThat(balance(admin, b, flour)).isEqualByComparingTo("100");
    }

    private CurrentUser adminUser() {
        return new CurrentUser(testData.admin("dono-" + UUID.randomUUID() + "@pizzaria.com").getId(), Role.ADMIN,
                Set.of());
    }

    private BigDecimal balance(CurrentUser user, UUID unit, UUID ingredient) {
        return stockService.list(user, unit, null, null, false, org.springframework.data.domain.Pageable.ofSize(100))
                .content().stream()
                .filter(item -> item.ingredient().id().equals(ingredient))
                .findFirst().orElseThrow().quantity();
    }

    /** Solta todas as tarefas no mesmo instante (o latch), para elas brigarem pelo lock. */
    private static <T> List<T> runTogether(List<Callable<T>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<T>> futures = new ArrayList<>();
            for (Callable<T> task : tasks) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return task.call();
                }));
            }
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get());
            }
            return results;
        } finally {
            pool.shutdown();
        }
    }

    private static QuantityRequest kg(String amount) {
        return new QuantityRequest(new BigDecimal(amount), MeasureUnit.KG);
    }
}
