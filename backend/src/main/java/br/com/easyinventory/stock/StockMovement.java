package br.com.easyinventory.stock;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;

import br.com.easyinventory.shared.domain.Texts;
import br.com.easyinventory.shared.error.InvalidDataException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Uma entrada ou saída de estoque, com quem fez, quando e por quê. É o histórico: nunca
 * é editada nem apagada, por isso não tem nenhum método que mude o estado.
 *
 * quantity tem sinal (positivo entra, negativo sai) e está na medida base. Assim o saldo
 * de um ingrediente é a soma dos movimentos dele, e um relatório de perdas é um SUM simples.
 *
 * Cada tipo tem um método de fábrica com só os campos que fazem sentido para ele: uma
 * compra sempre aponta para a compra, uma transferência sempre aponta para a outra loja,
 * a baixa e o estorno de um pedido sempre apontam para o pedido.
 */
@Entity
@Table(name = "stock_movements")
public class StockMovement {

    static final int REASON_MAX_LENGTH = 255;

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID unitId;

    @Column(nullable = false)
    private UUID ingredientId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MovementType type;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal quantity;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal balanceAfter;

    @Column(length = REASON_MAX_LENGTH)
    private String reason;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @CreationTimestamp
    private ZonedDateTime createdAt;

    private UUID purchaseId;

    private UUID transferId;

    private UUID counterpartUnitId;

    private UUID orderId;

    protected StockMovement() {
        // exigido pelo JPA
    }

    private StockMovement(BalanceChange change, MovementType type, String reason) {
        if (!type.accepts(change.delta().signum())) {
            throw new InvalidDataException("Quantidade inválida para o tipo " + type, "INVALID_QUANTITY");
        }
        this.id = UUID.randomUUID();
        this.unitId = change.unitId();
        this.ingredientId = change.ingredientId();
        this.type = type;
        this.quantity = change.delta();
        this.balanceAfter = change.balanceAfter();
        this.createdBy = change.userId();
        this.reason = Texts.optional(reason, REASON_MAX_LENGTH, "O motivo", "INVALID_REASON");
    }

    static StockMovement purchase(BalanceChange change, UUID purchaseId) {
        StockMovement movement = new StockMovement(change, MovementType.PURCHASE, null);
        movement.purchaseId = purchaseId;
        return movement;
    }

    /** Desperdício ou descarte por validade. Motivo opcional ("massa queimada"). */
    static StockMovement loss(BalanceChange change, MovementType type, String reason) {
        if (!type.isLoss()) {
            throw new InvalidDataException("Perda é WASTE ou SPOILAGE", "INVALID_MOVEMENT_TYPE");
        }
        return new StockMovement(change, type, reason);
    }

    /** Ajuste de inventário: o motivo é obrigatório, porque é o único movimento sem origem conhecida. */
    static StockMovement adjustment(BalanceChange change, String reason) {
        return new StockMovement(change, MovementType.ADJUSTMENT,
                Texts.required(reason, REASON_MAX_LENGTH, "O motivo", "INVALID_REASON"));
    }

    /** Uma ponta da transferência. As duas pontas recebem o mesmo transferId. */
    static StockMovement transfer(BalanceChange change, MovementType type, UUID transferId, UUID otherUnitId,
            String reason) {
        StockMovement movement = new StockMovement(change, type, reason);
        movement.transferId = transferId;
        movement.counterpartUnitId = otherUnitId;
        return movement;
    }

    /** Baixa de um ingrediente da ficha técnica, quando o pedido vai para o preparo. */
    static StockMovement orderConsumption(BalanceChange change, UUID orderId) {
        return forOrder(change, MovementType.ORDER_CONSUMPTION, orderId, null);
    }

    /** Estorno de uma baixa: o pedido foi cancelado em preparo. O motivo é o do cancelamento. */
    static StockMovement orderReversal(BalanceChange change, UUID orderId, String reason) {
        return forOrder(change, MovementType.ORDER_REVERSAL, orderId, reason);
    }

    /** Desperdício de um pedido cancelado em preparo, quando os ingredientes não voltam. */
    static StockMovement orderDiscard(BalanceChange change, UUID orderId, String reason) {
        return forOrder(change, MovementType.WASTE, orderId, reason);
    }

    private static StockMovement forOrder(BalanceChange change, MovementType type, UUID orderId, String reason) {
        StockMovement movement = new StockMovement(change, type, reason);
        movement.orderId = orderId;
        return movement;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUnitId() {
        return unitId;
    }

    public UUID getIngredientId() {
        return ingredientId;
    }

    public MovementType getType() {
        return type;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getBalanceAfter() {
        return balanceAfter;
    }

    public String getReason() {
        return reason;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public ZonedDateTime getCreatedAt() {
        return createdAt;
    }

    public UUID getPurchaseId() {
        return purchaseId;
    }

    public UUID getTransferId() {
        return transferId;
    }

    public UUID getCounterpartUnitId() {
        return counterpartUnitId;
    }

    public UUID getOrderId() {
        return orderId;
    }

    /**
     * O que mudou no saldo: em que unidade, de que ingrediente, quanto (com sinal), como
     * ficou e quem fez. Agrupa os campos que todo tipo de movimento tem.
     */
    record BalanceChange(UUID unitId, UUID ingredientId, BigDecimal delta, BigDecimal balanceAfter, UUID userId) {
    }
}
