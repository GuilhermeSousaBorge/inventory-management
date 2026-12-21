package br.com.easyinventory.orders;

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
 * Um item do pedido: qual variação, quantas e o preço de uma no momento da venda.
 *
 * O preço é copiado do cardápio quando o item entra no pedido: se a Margherita G subir de
 * preço amanhã, o pedido de hoje continua com o total de hoje.
 *
 * Só o Order cria e altera itens (métodos sem "public").
 */
@Entity
@Table(name = "order_items")
public class OrderItem {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private Order order;

    @Column(nullable = false)
    private UUID variantId;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_price_cents", nullable = false)
    private Money unitPrice;

    protected OrderItem() {
        // exigido pelo JPA
    }

    OrderItem(Order order, Order.ItemData data) {
        this.id = UUID.randomUUID();
        this.order = order;
        this.variantId = data.variantId();
        this.unitPrice = data.unitPrice();
        changeQuantity(data.quantity());
    }

    /** Só a quantidade muda: o preço fica o do momento em que o item entrou. */
    void changeQuantity(int newQuantity) {
        this.quantity = newQuantity;
    }

    public Money subtotal() {
        return unitPrice.times(quantity);
    }

    public UUID getVariantId() {
        return variantId;
    }

    public int getQuantity() {
        return quantity;
    }

    public Money getUnitPrice() {
        return unitPrice;
    }
}
