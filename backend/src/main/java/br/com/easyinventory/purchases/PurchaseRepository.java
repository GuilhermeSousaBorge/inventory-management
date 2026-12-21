package br.com.easyinventory.purchases;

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
}
