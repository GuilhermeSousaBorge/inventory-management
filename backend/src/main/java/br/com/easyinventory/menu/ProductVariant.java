package br.com.easyinventory.menu;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.hibernate.annotations.BatchSize;

import br.com.easyinventory.shared.domain.Money;
import br.com.easyinventory.shared.domain.Texts;
import br.com.easyinventory.shared.error.InvalidDataException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

/**
 * Versão vendável de um produto: "Margherita G", "Coca-Cola lata (Única)". Preço e ficha
 * técnica ficam aqui, e não no produto (ADR 008), porque cada tamanho gasta e custa
 * diferente.
 *
 * Nunca é apagada: pedidos antigos apontam para ela. Quando sai do cardápio, fica
 * inativa (ADR 010). Quem cria, muda e desativa é o Product, dono do agregado.
 */
@Entity
@Table(name = "product_variants")
public class ProductVariant {

    static final int NAME_MAX_LENGTH = 40;

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(nullable = false, length = NAME_MAX_LENGTH)
    private String name;

    @Column(name = "price_cents", nullable = false)
    private Money price;

    @Column(nullable = false)
    private boolean active;

    /**
     * A ficha pode ser refeita à vontade (orphanRemoval apaga a linha que sai da lista):
     * a baixa grava o que consumiu nos movimentos, então pedidos antigos não dependem dela.
     */
    @OneToMany(mappedBy = "variant", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 100)
    private List<RecipeItem> recipe = new ArrayList<>();

    protected ProductVariant() {
        // exigido pelo JPA
    }

    ProductVariant(Product product, Product.VariantData data) {
        this.id = UUID.randomUUID();
        this.product = product;
        this.name = Texts.required(data.name(), NAME_MAX_LENGTH, "O nome da variação", "INVALID_VARIANT_NAME");
        change(data);
    }

    /** Novo preço e nova ficha. Também reativa a variação, se ela tinha saído do cardápio. */
    void change(Product.VariantData data) {
        if (data.price() == null) {
            throw new InvalidDataException("O preço é obrigatório", "INVALID_PRICE");
        }
        this.price = data.price();
        this.active = true;
        replaceRecipe(data.recipe());
    }

    void deactivate() {
        this.active = false;
    }

    /** Mesmo nome, sem diferenciar maiúsculas: "g" e "G" são a mesma variação. */
    boolean isNamed(String otherName) {
        return name.equalsIgnoreCase(otherName.trim());
    }

    /**
     * Troca a ficha, atualizando no lugar os ingredientes que continuam. Mesmo motivo da
     * Purchase.replaceItems: o Hibernate faz INSERT antes de DELETE no flush, e apagar e
     * recriar o mesmo ingrediente bateria no índice único (variant_id, ingredient_id).
     */
    private void replaceRecipe(List<Product.RecipeLine> lines) {
        if (lines == null || lines.isEmpty()) {
            throw new InvalidDataException("A variação %s precisa de pelo menos um ingrediente na ficha técnica"
                    .formatted(name), "EMPTY_RECIPE");
        }
        Set<UUID> ingredientIds = new HashSet<>();
        lines.forEach(line -> {
            if (!ingredientIds.add(line.ingredientId())) {
                throw new InvalidDataException("Ingrediente repetido na ficha da variação " + name,
                        "DUPLICATE_INGREDIENT");
            }
        });
        Map<UUID, RecipeItem> current = recipe.stream()
                .collect(Collectors.toMap(RecipeItem::getIngredientId, Function.identity()));
        recipe.removeIf(item -> !ingredientIds.contains(item.getIngredientId()));
        lines.forEach(line -> {
            RecipeItem existing = current.get(line.ingredientId());
            if (existing != null) {
                existing.change(line);
                return;
            }
            recipe.add(new RecipeItem(this, line));
        });
    }

    public UUID getId() {
        return id;
    }

    public Product getProduct() {
        return product;
    }

    public String getName() {
        return name;
    }

    public Money getPrice() {
        return price;
    }

    public boolean isActive() {
        return active;
    }

    /** Cópia só de leitura, como em Purchase.getItems(). */
    public List<RecipeItem> getRecipe() {
        return List.copyOf(recipe);
    }
}
