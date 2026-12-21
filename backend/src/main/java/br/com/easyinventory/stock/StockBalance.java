package br.com.easyinventory.stock;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import br.com.easyinventory.shared.error.BusinessRuleException;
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
 * - O saldo nunca fica negativo nas saídas manuais (INSUFFICIENT_STOCK).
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
     */
    BigDecimal apply(BigDecimal delta) {
        BigDecimal result = quantity.add(delta);
        if (result.signum() < 0) {
            throw new BusinessRuleException("Saldo insuficiente: há %s e a saída pede %s".formatted(
                    quantity.stripTrailingZeros().toPlainString(), delta.negate().stripTrailingZeros().toPlainString()),
                    "INSUFFICIENT_STOCK");
        }
        this.quantity = result;
        return result;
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
