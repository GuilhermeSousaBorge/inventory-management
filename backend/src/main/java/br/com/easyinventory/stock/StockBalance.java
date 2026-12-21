package br.com.easyinventory.stock;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Saldo de um ingrediente numa unidade, e o estoque mínimo dessa unidade.
 *
 * Regras que moram aqui (docs/dominio.md):
 * - O saldo nunca é editado direto: só muda por apply(), chamado junto com a gravação
 *   de um StockMovement. Não há setter.
 * - O saldo nunca fica negativo por uma saída manual (INSUFFICIENT_STOCK). A exceção é
 *   o consumo por pedido (applyAllowingNegative): a pizza está sendo feita, então o
 *   saldo negativo só mostra que o inventário está errado e precisa de ajuste (ADR 013).
 *
 * Quantidades na medida BASE (g, ml, un), como no banco. Quem converte do que a pessoa
 * digitou é o service, via IngredientSummary.
 *
 * Unidade e ingrediente ficam como ids, e não como @ManyToOne para as entidades de
 * units e catalog: o módulo stock conversa com os outros só pelos Services deles.
 *
 * Esta entidade não é criada com new: a linha nasce por um INSERT ... ON CONFLICT no
 * repositório (veja StockBalanceRepository.insertIfMissing), por causa de concorrência.
 */
@Entity
@Table(name = "stock_balances")
public class StockBalance {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID unitId;

    @Column(nullable = false)
    private UUID ingredientId;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal quantity;

    @Column(precision = 14, scale = 3)
    private BigDecimal minimumQuantity;

    @CreationTimestamp
    private ZonedDateTime createdAt;

    @UpdateTimestamp
    private ZonedDateTime updatedAt;

    protected StockBalance() {
        // exigido pelo JPA
    }

    /**
     * Soma uma quantidade com sinal ao saldo e devolve o saldo novo, que vai gravado no
     * movimento (balance_after). Só deve ser chamado com a linha travada (lock pessimista),
     * senão duas saídas simultâneas podem ler o mesmo saldo e as duas passarem.
     *
     * Uma SAÍDA que deixaria o saldo negativo é recusada. Uma ENTRADA sempre passa, mesmo
     * que o saldo continue negativo depois dela: se um pedido deixou -3 kg e chegou uma
     * compra de 2 kg, recusar a compra só pioraria o inventário.
     */
    BigDecimal apply(BigDecimal delta) {
        BigDecimal result = quantity.add(delta);
        if (delta.signum() < 0 && result.signum() < 0) {
            throw new InsufficientStockException(quantity, delta.negate());
        }
        this.quantity = result;
        return result;
    }

    /**
     * Igual a apply(), mas aceita saldo negativo. Só para o que acontece por causa de um
     * pedido (baixa, estorno e descarte do cancelamento), nunca para saída manual.
     */
    BigDecimal applyAllowingNegative(BigDecimal delta) {
        this.quantity = quantity.add(delta);
        return quantity;
    }

    /** Diferença entre a contagem física e o saldo do sistema: positiva se sobrou, negativa se faltou. */
    BigDecimal differenceTo(BigDecimal counted) {
        return counted.subtract(quantity);
    }

    /** null tira o mínimo (o ingrediente deixa de entrar no alerta desta unidade). */
    void defineMinimum(BigDecimal minimum) {
        this.minimumQuantity = minimum;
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

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getMinimumQuantity() {
        return minimumQuantity;
    }
}
