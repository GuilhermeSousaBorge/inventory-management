package br.com.easyinventory.orders;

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
 * Acesso à tabela orders. Como em PurchaseRepository: uma busca para o admin (todas as
 * unidades) e outra para gerente e atendente (só as do vínculo). "CustomerOrder" é o nome
 * da entidade nas consultas (veja o comentário em Order).
 */
public interface OrderRepository extends JpaRepository<Order, UUID> {

    @Query("""
            select o from CustomerOrder o
            where (:unitId is null or o.unitId = :unitId)
              and (:status is null or o.status = :status)
            """)
    Page<Order> search(@Param("unitId") UUID unitId, @Param("status") OrderStatus status, Pageable pageable);

    @Query("""
            select o from CustomerOrder o
            where o.unitId in :unitIds
              and (:unitId is null or o.unitId = :unitId)
              and (:status is null or o.status = :status)
            """)
    Page<Order> searchWithin(@Param("unitIds") Collection<UUID> unitIds, @Param("unitId") UUID unitId,
            @Param("status") OrderStatus status, Pageable pageable);

    /**
     * Trava o pedido (SELECT ... FOR UPDATE) antes de qualquer mudança. Sem isso, dois
     * cliques em "Preparar" leriam PENDING e dariam baixa duas vezes, e um "Cancelar" junto
     * com um "Concluir" poderiam estornar um pedido que acabou de ser entregue.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CustomerOrder o where o.id = :id")
    Optional<Order> findForUpdate(@Param("id") UUID id);

    /**
     * Pedidos concluídos nas unidades, pela data de conclusão (closed_at), no período
     * [from, to). Usa o índice parcial orders_completed_idx (V5).
     */
    @Query("""
            select count(o) from CustomerOrder o
            where o.status = br.com.easyinventory.orders.OrderStatus.COMPLETED
              and o.unitId in :unitIds
              and o.closedAt >= :from
              and o.closedAt < :to
            """)
    long countCompleted(@Param("unitIds") Collection<UUID> unitIds, @Param("from") ZonedDateTime from,
            @Param("to") ZonedDateTime to);

    /**
     * O que cada variação vendeu nos pedidos concluídos do período. SQL nativo pelo mesmo
     * motivo de PurchaseRepository.costTotals: unit_price_cents é Money na entidade, e o
     * JPQL não multiplica nem soma um tipo convertido.
     *
     * O preço é o do item (o do momento da venda), nunca o do cardápio de hoje.
     */
    @Query(value = """
            select oi.variant_id as variantId, sum(oi.quantity) as quantity,
                   sum(oi.quantity * oi.unit_price_cents) as revenueCents
            from order_items oi
            join orders o on o.id = oi.order_id
            where o.status = 'COMPLETED'
              and o.unit_id in (:unitIds)
              and o.closed_at >= :from
              and o.closed_at < :to
            group by oi.variant_id
            """, nativeQuery = true)
    List<VariantTotals> salesByVariant(@Param("unitIds") Collection<UUID> unitIds,
            @Param("from") ZonedDateTime from, @Param("to") ZonedDateTime to);

    /** Uma linha de salesByVariant (projeção por interface, como em PurchaseRepository). */
    interface VariantTotals {
        UUID getVariantId();

        long getQuantity();

        long getRevenueCents();
    }
}
