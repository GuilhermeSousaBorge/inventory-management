package br.com.easyinventory.purchases;

import java.math.BigDecimal;
import java.util.UUID;

import br.com.easyinventory.shared.domain.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Um item da compra: ingrediente, quantidade (na medida base) e o preço total do item.
 *
 * O preço é o total da linha da nota ("25 kg de farinha, R$ 112,50"), e não o preço
 * por kg: é o número que a pessoa tem na mão e evita arredondar centavos de preço
 * unitário. O preço por kg, se um relatório precisar, é total / quantidade.
 *
 * Só a Purchase cria e altera itens (métodos sem "public"): o item não tem vida própria.
 */
@Entity
@Table(name = "purchase_items")
public class PurchaseItem {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_id")
    private Purchase purchase;

    @Column(nullable = false)
    private UUID ingredientId;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal quantity;

    @Column(name = "total_cents", nullable = false)
    private Money total;

    protected PurchaseItem() {
        // exigido pelo JPA
    }

    PurchaseItem(Purchase purchase, Purchase.ItemData data) {
        this.id = UUID.randomUUID();
        this.purchase = purchase;
        this.ingredientId = data.ingredientId();
        change(data);
    }

    void change(Purchase.ItemData data) {
        this.quantity = data.baseQuantity();
        this.total = data.total();
    }

    public UUID getId() {
        return id;
    }

    public UUID getIngredientId() {
        return ingredientId;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public Money getTotal() {
        return total;
    }
}
