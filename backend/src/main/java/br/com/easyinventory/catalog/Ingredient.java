package br.com.easyinventory.catalog;

import java.time.ZonedDateTime;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import br.com.easyinventory.shared.domain.MeasureUnit;
import br.com.easyinventory.shared.domain.Texts;
import br.com.easyinventory.shared.error.InvalidDataException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Insumo controlado no estoque (farinha, mussarela, caixa de pizza).
 *
 * O que NÃO está aqui, de propósito: saldo e estoque mínimo (são por unidade, F2),
 * custo médio (vem das compras, F2) e validade (não há lotes por ora).
 *
 * measureUnit é a medida em que o ingrediente aparece na tela. Trocar de kg para g é
 * seguro; trocar de grandeza (kg para L) é recusado, porque na F2 o saldo gravado na
 * base (g) passaria a ser lido como ml.
 */
@Entity
@Table(name = "ingredients")
public class Ingredient {

    static final int NAME_MAX_LENGTH = 120;
    static final int DESCRIPTION_MAX_LENGTH = 255;

    @Id
    private UUID id;

    @Column(nullable = false, length = NAME_MAX_LENGTH)
    private String name;

    @Column(length = DESCRIPTION_MAX_LENGTH)
    private String description;

    /**
     * LAZY: a categoria só é buscada se alguém a usar. Por padrão o @ManyToOne é EAGER,
     * o que faria uma consulta a mais por ingrediente em toda lista.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id")
    private Category category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 5)
    private MeasureUnit measureUnit;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "default_supplier_id")
    private Supplier defaultSupplier;

    @Column(nullable = false)
    private boolean active;

    @CreationTimestamp
    private ZonedDateTime createdAt;

    @UpdateTimestamp
    private ZonedDateTime updatedAt;

    protected Ingredient() {
        // exigido pelo JPA
    }

    private Ingredient(IngredientData data) {
        this.id = UUID.randomUUID();
        this.active = true;
        apply(data);
    }

    public static Ingredient create(IngredientData data) {
        return new Ingredient(data);
    }

    public void update(IngredientData data) {
        if (data.measureUnit() != null && !measureUnit.isCompatibleWith(data.measureUnit())) {
            throw new InvalidDataException(
                    "Não dá para trocar %s por %s: as grandezas são diferentes".formatted(measureUnit.symbol(),
                            data.measureUnit().symbol()),
                    "INCOMPATIBLE_UNITS");
        }
        apply(data);
    }

    private void apply(IngredientData data) {
        if (data.category() == null) {
            throw new InvalidDataException("A categoria é obrigatória", "INVALID_CATEGORY");
        }
        if (data.measureUnit() == null) {
            throw new InvalidDataException("A medida é obrigatória", "INVALID_MEASURE_UNIT");
        }
        this.name = Texts.required(data.name(), NAME_MAX_LENGTH, "O nome", "INVALID_INGREDIENT_NAME");
        this.description = Texts.optional(data.description(), DESCRIPTION_MAX_LENGTH, "A descrição",
                "INVALID_INGREDIENT_DESCRIPTION");
        this.category = data.category();
        this.measureUnit = data.measureUnit();
        this.defaultSupplier = data.defaultSupplier();
    }

    public void deactivate() {
        this.active = false;
    }

    public void activate() {
        this.active = true;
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

    public Category getCategory() {
        return category;
    }

    public MeasureUnit getMeasureUnit() {
        return measureUnit;
    }

    public Supplier getDefaultSupplier() {
        return defaultSupplier;
    }

    public boolean isActive() {
        return active;
    }

    /** Campos do ingrediente, com categoria e fornecedor já carregados e conferidos pelo service. */
    public record IngredientData(String name, String description, Category category, MeasureUnit measureUnit,
            Supplier defaultSupplier) {
    }
}
