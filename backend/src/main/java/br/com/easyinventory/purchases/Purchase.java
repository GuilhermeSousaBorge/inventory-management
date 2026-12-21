package br.com.easyinventory.purchases;

import java.math.BigDecimal;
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
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

/**
 * Uma compra a um fornecedor, para uma unidade.
 *
 * Regras que moram aqui:
 * - Só a compra PENDING pode ser editada, recebida ou cancelada (PURCHASE_NOT_PENDING).
 * - Tem pelo menos um item, e cada ingrediente aparece uma vez só.
 * - A unidade não muda depois de criada: compra para outra loja é outra compra.
 *
 * Quem dá entrada no estoque é o PurchaseService, chamando o StockService logo depois de
 * receive(), na mesma transação.
 */
@Entity
@Table(name = "purchases")
public class Purchase {

    static final int NOTES_MAX_LENGTH = 500;

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID unitId;

    @Column(nullable = false)
    private UUID supplierId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PurchaseStatus status;

    @Column(length = NOTES_MAX_LENGTH)
    private String notes;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @CreationTimestamp
    private ZonedDateTime createdAt;

    @UpdateTimestamp
    private ZonedDateTime updatedAt;

    @Column(name = "closed_by")
    private UUID closedBy;

    private ZonedDateTime closedAt;

    /**
     * cascade ALL + orphanRemoval: os itens são gravados e apagados junto com a compra;
     * tirar um item da lista apaga a linha. @BatchSize: numa página de compras, os itens
     * de todas vêm numa consulta só, em vez de uma por compra.
     */
    @OneToMany(mappedBy = "purchase", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 100)
    private List<PurchaseItem> items = new ArrayList<>();

    protected Purchase() {
        // exigido pelo JPA
    }

    private Purchase(UUID unitId, UUID createdBy) {
        this.id = UUID.randomUUID();
        this.unitId = unitId;
        this.createdBy = createdBy;
        this.status = PurchaseStatus.PENDING;
    }

    public static Purchase create(UUID unitId, PurchaseData data, UUID createdBy) {
        Purchase purchase = new Purchase(unitId, createdBy);
        purchase.apply(data);
        return purchase;
    }

    public void update(PurchaseData data) {
        requirePending();
        apply(data);
    }

    /** Marca como recebida. O service dá a entrada no estoque em seguida. */
    public void receive(UUID userId) {
        close(PurchaseStatus.RECEIVED, userId);
    }

    public void cancel(UUID userId) {
        close(PurchaseStatus.CANCELED, userId);
    }

    public Money total() {
        return items.stream().map(PurchaseItem::getTotal).reduce(Money.ZERO, Money::plus);
    }

    private void close(PurchaseStatus newStatus, UUID userId) {
        requirePending();
        this.status = newStatus;
        this.closedBy = userId;
        this.closedAt = ZonedDateTime.now();
    }

    private void requirePending() {
        if (status == PurchaseStatus.PENDING) {
            return;
        }
        throw new BusinessRuleException("Só compras pendentes podem ser alteradas", "PURCHASE_NOT_PENDING");
    }

    private void apply(PurchaseData data) {
        if (data.supplierId() == null) {
            throw new InvalidDataException("O fornecedor é obrigatório", "INVALID_SUPPLIER");
        }
        this.supplierId = data.supplierId();
        this.notes = Texts.optional(data.notes(), NOTES_MAX_LENGTH, "A observação", "INVALID_PURCHASE_NOTES");
        replaceItems(data.items());
    }

    /**
     * Troca os itens pelos novos, atualizando no lugar os que já existem.
     *
     * Por que não "apaga tudo e insere de novo": o Hibernate executa os INSERTs antes dos
     * DELETEs no flush. Apagar e recriar o mesmo ingrediente bateria no índice único
     * (purchase_id, ingredient_id) antes de a linha velha sumir.
     */
    private void replaceItems(List<ItemData> newItems) {
        if (newItems == null || newItems.isEmpty()) {
            throw new InvalidDataException("A compra precisa de pelo menos um item", "EMPTY_PURCHASE");
        }
        Set<UUID> ingredientIds = new HashSet<>();
        newItems.forEach(item -> {
            if (!ingredientIds.add(item.ingredientId())) {
                throw new InvalidDataException("Ingrediente repetido na compra", "DUPLICATE_INGREDIENT");
            }
        });
        Map<UUID, PurchaseItem> current = items.stream()
                .collect(Collectors.toMap(PurchaseItem::getIngredientId, Function.identity()));
        items.removeIf(item -> !ingredientIds.contains(item.getIngredientId()));
        newItems.forEach(data -> {
            PurchaseItem existing = current.get(data.ingredientId());
            if (existing != null) {
                existing.change(data);
                return;
            }
            items.add(new PurchaseItem(this, data));
        });
    }

    public UUID getId() {
        return id;
    }

    public UUID getUnitId() {
        return unitId;
    }

    public UUID getSupplierId() {
        return supplierId;
    }

    public PurchaseStatus getStatus() {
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

    public UUID getClosedBy() {
        return closedBy;
    }

    public ZonedDateTime getClosedAt() {
        return closedAt;
    }

    /** Cópia só de leitura: ninguém de fora mexe na lista sem passar pelas regras. */
    public List<PurchaseItem> getItems() {
        return List.copyOf(items);
    }

    /** Campos editáveis da compra, com fornecedor e ingredientes já conferidos pelo service. */
    public record PurchaseData(UUID supplierId, String notes, List<ItemData> items) {
    }

    /** Um item já convertido: quantidade na medida base e preço total em centavos. */
    public record ItemData(UUID ingredientId, BigDecimal baseQuantity, Money total) {
    }
}
