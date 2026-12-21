package br.com.easyinventory.orders;

import java.util.Collection;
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
}
