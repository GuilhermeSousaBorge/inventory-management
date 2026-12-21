package br.com.easyinventory.menu;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Uma linha da ficha técnica: quanto de um ingrediente uma variação consome
 * ("Margherita G: 250 g de mussarela").
 *
 * A quantidade fica na medida base (g, ml, un), como no estoque, para a baixa não precisar
 * converter nada. O ingrediente fica como id: o módulo menu conversa com o catalog só pelo
 * IngredientService.
 *
 * Só a ProductVariant cria e altera linhas da ficha (métodos sem "public").
 */
@Entity
@Table(name = "recipe_items")
public class RecipeItem {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "variant_id")
    private ProductVariant variant;

    @Column(nullable = false)
    private UUID ingredientId;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal quantity;

    protected RecipeItem() {
        // exigido pelo JPA
    }

    RecipeItem(ProductVariant variant, Product.RecipeLine line) {
        this.id = UUID.randomUUID();
        this.variant = variant;
        this.ingredientId = line.ingredientId();
        change(line);
    }

    void change(Product.RecipeLine line) {
        this.quantity = line.baseQuantity();
    }

    public UUID getIngredientId() {
        return ingredientId;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }
}
