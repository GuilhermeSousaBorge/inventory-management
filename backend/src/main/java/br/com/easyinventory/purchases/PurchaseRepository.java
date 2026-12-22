package br.com.easyinventory.purchases;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

/**
 * Acesso à tabela purchases. Duas buscas, como em UnitRepository: a do admin (todas as
 * unidades) e a do gerente (só as unidades do vínculo).
 */
public interface PurchaseRepository extends JpaRepository<Purchase, UUID> {

    @Query("""
            select p from Purchase p
            where (:unitId is null or p.unitId = :unitId)
              and (:status is null or p.status = :status)
              and (:supplierId is null or p.supplierId = :supplierId)
            """)
    Page<Purchase> search(@Param("unitId") UUID unitId, @Param("status") PurchaseStatus status,
            @Param("supplierId") UUID supplierId, Pageable pageable);

    @Query("""
            select p from Purchase p
            where p.unitId in :unitIds
              and (:unitId is null or p.unitId = :unitId)
              and (:status is null or p.status = :status)
              and (:supplierId is null or p.supplierId = :supplierId)
            """)
    Page<Purchase> searchWithin(@Param("unitIds") Collection<UUID> unitIds, @Param("unitId") UUID unitId,
            @Param("status") PurchaseStatus status, @Param("supplierId") UUID supplierId, Pageable pageable);

    /**
     * Trava a compra (SELECT ... FOR UPDATE) antes de editar, receber ou cancelar. Sem
     * isso, dois cliques em "Receber" ao mesmo tempo leriam PENDING e dariam entrada no
     * estoque duas vezes. Com o lock, o segundo espera e então vê RECEIVED.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Purchase p where p.id = :id")
    Optional<Purchase> findForUpdate(@Param("id") UUID id);

    /**
     * Totais pagos e comprados por ingrediente, nas compras recebidas antes de uma data
     * (base do custo médio dos relatórios). Todas as unidades entram, porque o catálogo é
     * um só e a transferência entre lojas não leva custo junto (decisão da F4).
     *
     * SQL nativo porque soma total_cents, que na entidade é o tipo Money (com conversor), e
     * o JPQL não soma um tipo convertido. O resultado vem numa projeção por interface: o
     * Spring Data cria um objeto que responde getIngredientId() etc. a partir das colunas
     * com o mesmo nome (os "as" da consulta).
     */
    @Query(value = """
            select pi.ingredient_id as ingredientId, sum(pi.total_cents) as totalCents, sum(pi.quantity) as quantity
            from purchase_items pi
            join purchases p on p.id = pi.purchase_id
            where p.status = 'RECEIVED'
              and p.closed_at < :until
              and pi.ingredient_id in (:ingredientIds)
            group by pi.ingredient_id
            """, nativeQuery = true)
    List<CostTotals> costTotals(@Param("ingredientIds") Collection<UUID> ingredientIds,
            @Param("until") ZonedDateTime until);

    /** Quantidades compradas e ainda não recebidas pela unidade (previsão de compras, F5). */
    @Query("""
            select new br.com.easyinventory.purchases.PendingQuantity(i.ingredientId, sum(i.quantity))
            from PurchaseItem i
            where i.purchase.unitId = :unitId
              and i.purchase.status = br.com.easyinventory.purchases.PurchaseStatus.PENDING
            group by i.ingredientId
            """)
    List<PendingQuantity> pendingQuantities(@Param("unitId") UUID unitId);

    /** Uma linha de costTotals. */
    interface CostTotals {
        UUID getIngredientId();

        long getTotalCents();

        BigDecimal getQuantity();
    }
}
