package br.com.easyinventory.orders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.easyinventory.orders.Order.ItemData;
import br.com.easyinventory.orders.Order.OrderData;
import br.com.easyinventory.shared.domain.Money;
import br.com.easyinventory.shared.error.BusinessException;
import br.com.easyinventory.stock.CanceledOrderStock;

/** Regras de estado do pedido, sem banco: o ciclo, o cancelamento e o preço do item. */
class OrderTest {

    private static final UUID USER = UUID.randomUUID();
    private static final UUID PIZZA = UUID.randomUUID();

    @Test
    void cicloNormal() {
        Order order = pending();
        order.start(USER);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.IN_PREPARATION);
        assertThat(order.getStartedBy()).isEqualTo(USER);
        order.complete(USER);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(order.getClosedAt()).isNotNull();
    }

    @Test
    void cancelarPendenteNaoPedeEstornoNemDestino() {
        Order order = pending();
        assertThat(order.cancel(USER, null, CanceledOrderStock.DISCARD)).isFalse();
        assertThat(order.getCanceledStock()).isNull();
    }

    @Test
    void cancelarEmPreparoPedeEstornoMotivoEUsaRetornoComoPadrao() {
        Order order = pending();
        order.start(USER);
        assertThatThrownBy(() -> order.cancel(USER, " ", null)).isInstanceOf(BusinessException.class);
        assertThat(order.cancel(USER, "cliente desistiu", null)).isTrue();
        assertThat(order.getCanceledStock()).isEqualTo(CanceledOrderStock.RETURN);
    }

    @Test
    void concluidoNaoCancelaNemVoltaAoPreparo() {
        Order order = pending();
        order.start(USER);
        order.complete(USER);
        assertThatThrownBy(() -> order.cancel(USER, "tarde", null)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> order.start(USER)).isInstanceOf(BusinessException.class);
    }

    @Test
    void itemQueContinuaGuardaOPrecoComQueEntrou() {
        Order order = pending();
        order.update(new OrderData(null, List.of(new ItemData(PIZZA, 2, Money.ofCents(9999)))));
        assertThat(order.total()).isEqualTo(Money.ofCents(10000));
    }

    private static Order pending() {
        return Order.create(UUID.randomUUID(), new OrderData("sem cebola",
                List.of(new ItemData(PIZZA, 1, Money.ofCents(5000)))), USER);
    }
}
