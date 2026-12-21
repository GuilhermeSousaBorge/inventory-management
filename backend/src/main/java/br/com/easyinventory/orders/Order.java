package br.com.easyinventory.orders;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import br.com.easyinventory.shared.domain.Money;
import br.com.easyinventory.shared.domain.Texts;
import br.com.easyinventory.shared.error.BusinessRuleException;
import br.com.easyinventory.shared.error.InvalidDataException;
import br.com.easyinventory.stock.CanceledOrderStock;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

/**
 * Um pedido de cliente numa unidade.
 *
 * Regras de estado que moram aqui (o ciclo está desenhado em OrderStatus):
 * - Só o pedido PENDING pode ser editado ou ir para o preparo.
 * - Só o pedido IN_PREPARATION pode ser concluído.
 * - Cancelar vale a partir de PENDING ou IN_PREPARATION. No preparo, o motivo é
 *   obrigatório e quem cancela diz o que acontece com os ingredientes (RETURN ou DISCARD).
 *
 * Quem mexe no estoque é o OrderService, chamando o StockService logo depois de start() e
 * cancel(), na mesma transação.
 *
 * @Entity(name = "CustomerOrder"): "Order" é palavra reservada no JPQL (ORDER BY), e uma
 * consulta "select o from Order o" confunde o parser. A classe e a tabela continuam com o
 * nome do domínio; só o nome usado dentro das consultas muda.
 */
@Entity(name = "CustomerOrder")
@Table(name = "orders")
public class Order {

    static final int NOTES_MAX_LENGTH = 500;
    static final int CANCEL_REASON_MAX_LENGTH = 255;

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID unitId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private OrderStatus status;

    @Column(length = NOTES_MAX_LENGTH)
    private String notes;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @CreationTimestamp
    private ZonedDateTime createdAt;

    @UpdateTimestamp
    private ZonedDateTime updatedAt;

    @Column(name = "started_by")
    private UUID startedBy;

    private ZonedDateTime startedAt;

    @Column(name = "closed_by")
    private UUID closedBy;

    private ZonedDateTime closedAt;

    @Column(length = CANCEL_REASON_MAX_LENGTH)
    private String cancelReason;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private CanceledOrderStock canceledStock;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 100)
    private List<OrderItem> items = new ArrayList<>();

    protected Order() {
        // exigido pelo JPA
    }

    private Order(UUID unitId, UUID createdBy) {
        this.id = UUID.randomUUID();
        this.unitId = unitId;
        this.createdBy = createdBy;
        this.status = OrderStatus.PENDING;
    }

    public static Order create(UUID unitId, OrderData data, UUID createdBy) {
        Order order = new Order(unitId, createdBy);
        order.apply(data);
        return order;
    }

    public void update(OrderData data) {
        requireStatus(OrderStatus.PENDING, "Só pedidos pendentes podem ser editados");
        apply(data);
    }

    /** Vai para a cozinha. O service dá a baixa no estoque em seguida. */
    public void start(UUID userId) {
        requireStatus(OrderStatus.PENDING, "Só pedidos pendentes podem ir para o preparo");
        this.status = OrderStatus.IN_PREPARATION;
        this.startedBy = userId;
        this.startedAt = ZonedDateTime.now();
    }

    public void complete(UUID userId) {
        requireStatus(OrderStatus.IN_PREPARATION, "Só pedidos em preparo podem ser concluídos");
        close(OrderStatus.COMPLETED, userId);
    }

    /**
     * Cancela e diz se o estoque precisa ser estornado (o pedido já tinha dado baixa).
     *
     * Antes do preparo nada saiu do estoque: o motivo é opcional e o destino dos
     * ingredientes não se aplica. Durante o preparo o motivo é obrigatório, porque gera
     * movimentos no estoque, e o destino padrão é RETURN.
     */
    public boolean cancel(UUID userId, String reason, CanceledOrderStock destination) {
        if (status == OrderStatus.PENDING) {
            this.cancelReason = Texts.optional(reason, CANCEL_REASON_MAX_LENGTH, "O motivo", "INVALID_REASON");
            close(OrderStatus.CANCELED, userId);
            return false;
        }
        requireStatus(OrderStatus.IN_PREPARATION, "Pedido concluído ou cancelado não pode ser cancelado");
        this.cancelReason = Texts.required(reason, CANCEL_REASON_MAX_LENGTH, "O motivo do cancelamento",
                "INVALID_REASON");
        this.canceledStock = destinationOrDefault(destination);
        close(OrderStatus.CANCELED, userId);
        return true;
    }

    public Money total() {
        return items.stream().map(OrderItem::subtotal).reduce(Money.ZERO, Money::plus);
    }

    private static CanceledOrderStock destinationOrDefault(CanceledOrderStock destination) {
        if (destination == null) {
            return CanceledOrderStock.RETURN;
        }
        return destination;
    }

    private void close(OrderStatus newStatus, UUID userId) {
        this.status = newStatus;
        this.closedBy = userId;
        this.closedAt = ZonedDateTime.now();
    }

    private void requireStatus(OrderStatus expected, String message) {
        if (status == expected) {
            return;
        }
        throw new BusinessRuleException(message, "INVALID_ORDER_STATUS");
    }

    private void apply(OrderData data) {
        this.notes = Texts.optional(data.notes(), NOTES_MAX_LENGTH, "A observação", "INVALID_ORDER_NOTES");
        replaceItems(data.items());
    }

    /**
     * Troca os itens, atualizando no lugar os que continuam (mesmo motivo de
     * Purchase.replaceItems: o Hibernate faz INSERT antes de DELETE no flush). Item que
     * continua mantém o preço com que entrou; só a quantidade muda.
     */
    private void replaceItems(List<ItemData> newItems) {
        if (newItems == null || newItems.isEmpty()) {
            throw new InvalidDataException("O pedido precisa de pelo menos um item", "EMPTY_ORDER");
        }
        Set<UUID> variantIds = new HashSet<>();
        newItems.forEach(item -> {
            if (!variantIds.add(item.variantId())) {
                throw new InvalidDataException("Item repetido no pedido", "DUPLICATE_VARIANT");
            }
        });
        Map<UUID, OrderItem> current = items.stream()
                .collect(Collectors.toMap(OrderItem::getVariantId, Function.identity()));
        items.removeIf(item -> !variantIds.contains(item.getVariantId()));
        newItems.forEach(data -> {
            OrderItem existing = current.get(data.variantId());
            if (existing != null) {
                existing.changeQuantity(data.quantity());
                return;
            }
            items.add(new OrderItem(this, data));
        });
    }

    public UUID getId() {
        return id;
    }

    public UUID getUnitId() {
        return unitId;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public String getNotes() {
        return notes;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public ZonedDateTime getCreatedAt() {
        return createdAt;
    }

    public UUID getStartedBy() {
        return startedBy;
    }

    public ZonedDateTime getStartedAt() {
        return startedAt;
    }

    public UUID getClosedBy() {
        return closedBy;
    }

    public ZonedDateTime getClosedAt() {
        return closedAt;
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public CanceledOrderStock getCanceledStock() {
        return canceledStock;
    }

    /** Cópia só de leitura: ninguém de fora mexe na lista sem passar pelas regras. */
    public List<OrderItem> getItems() {
        return List.copyOf(items);
    }

    /** Campos editáveis do pedido, com as variações já conferidas pelo service. */
    public record OrderData(String notes, List<ItemData> items) {
    }

    /** Um item: variação, quantidade e o preço atual dela (usado só se o item for novo no pedido). */
    public record ItemData(UUID variantId, int quantity, Money unitPrice) {
    }
}
