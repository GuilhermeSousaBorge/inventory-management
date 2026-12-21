package br.com.easyinventory.menu;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import br.com.easyinventory.shared.domain.Money;
import br.com.easyinventory.shared.domain.Texts;
import br.com.easyinventory.shared.error.InvalidDataException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

/**
 * Item do cardápio (Margherita, Coca-Cola), dono das suas variações (ADR 008).
 *
 * Regras que moram aqui (docs/dominio.md, "Cardápio"):
 * - Tem pelo menos uma variação ativa; nomes de variação não se repetem no produto.
 * - Cada variação tem preço e pelo menos um ingrediente na ficha técnica.
 * - Variação nunca é apagada: a que sai da lista fica inativa, porque pedidos antigos
 *   apontam para ela.
 *
 * O cardápio é um só para todas as unidades (catálogo único): o preço é o mesmo em
 * todas as lojas.
 */
@Entity
@Table(name = "products")
public class Product {

    static final int NAME_MAX_LENGTH = 120;
    static final int DESCRIPTION_MAX_LENGTH = 255;

    @Id
    private UUID id;

    @Column(nullable = false, length = NAME_MAX_LENGTH)
    private String name;

    @Column(length = DESCRIPTION_MAX_LENGTH)
    private String description;

    @Column(nullable = false)
    private boolean active;

    @CreationTimestamp
    private ZonedDateTime createdAt;

    @UpdateTimestamp
    private ZonedDateTime updatedAt;

    /**
     * Sem orphanRemoval, de propósito: variação não é apagada, é desativada.
     * @BatchSize: numa página de produtos, as variações de todos vêm numa consulta só.
     */
    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL)
    @BatchSize(size = 100)
    private List<ProductVariant> variants = new ArrayList<>();

    protected Product() {
        // exigido pelo JPA
    }

    private Product(ProductData data) {
        this.id = UUID.randomUUID();
        this.active = true;
        apply(data);
    }

    public static Product create(ProductData data) {
        return new Product(data);
    }

    public void update(ProductData data) {
        apply(data);
    }

    public void deactivate() {
        this.active = false;
    }

    public void activate() {
        this.active = true;
    }

    private void apply(ProductData data) {
        this.name = Texts.required(data.name(), NAME_MAX_LENGTH, "O nome", "INVALID_PRODUCT_NAME");
        this.description = Texts.optional(data.description(), DESCRIPTION_MAX_LENGTH, "A descrição",
                "INVALID_PRODUCT_DESCRIPTION");
        replaceVariants(data.variants());
    }

    /**
     * Troca as variações pela lista nova. A variação é identificada pelo NOME dentro do
     * produto (sem diferenciar maiúsculas):
     * - nome que já existe: atualiza preço e ficha (e reativa, se estava inativa);
     * - nome novo: cria;
     * - variação ativa que não veio na lista: desativa.
     *
     * Por que pelo nome, e não pelo id: tirar o "G" e depois pôr de novo reaproveita a
     * mesma linha, então nunca existem duas linhas com o mesmo nome e o índice único
     * (product_id, lower(name)) não bate. Renomear "Grande" para "G" vira desativar uma e
     * criar a outra, e os pedidos antigos continuam mostrando "Grande".
     */
    private void replaceVariants(List<VariantData> newVariants) {
        if (newVariants == null || newVariants.isEmpty()) {
            throw new InvalidDataException("O produto precisa de pelo menos uma variação", "EMPTY_PRODUCT");
        }
        Set<String> names = new HashSet<>();
        newVariants.forEach(data -> {
            if (data.name() == null || !names.add(data.name().trim().toLowerCase(Locale.ROOT))) {
                throw new InvalidDataException("Variação repetida ou sem nome", "DUPLICATE_VARIANT");
            }
        });
        variants.stream()
                .filter(variant -> newVariants.stream().noneMatch(data -> variant.isNamed(data.name())))
                .forEach(ProductVariant::deactivate);
        newVariants.forEach(data -> {
            Optional<ProductVariant> existing = variants.stream()
                    .filter(variant -> variant.isNamed(data.name())).findFirst();
            if (existing.isPresent()) {
                existing.get().change(data);
                return;
            }
            variants.add(new ProductVariant(this, data));
        });
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public boolean isActive() {
        return active;
    }

    /** Só as variações que estão no cardápio. */
    public List<ProductVariant> getActiveVariants() {
        return variants.stream().filter(ProductVariant::isActive).toList();
    }

    /** Ingredientes usados em qualquer ficha do produto (ativa ou não). */
    public Set<UUID> ingredientIds() {
        Set<UUID> ids = new HashSet<>();
        variants.forEach(variant -> variant.getRecipe().forEach(item -> ids.add(item.getIngredientId())));
        return ids;
    }

    /** Campos editáveis do produto, com as fichas já convertidas e conferidas pelo service. */
    public record ProductData(String name, String description, List<VariantData> variants) {
    }

    /** Uma variação: nome, preço e ficha técnica. */
    public record VariantData(String name, Money price, List<RecipeLine> recipe) {
    }

    /** Uma linha da ficha, com a quantidade já na medida base do ingrediente. */
    public record RecipeLine(UUID ingredientId, BigDecimal baseQuantity) {
    }
}
