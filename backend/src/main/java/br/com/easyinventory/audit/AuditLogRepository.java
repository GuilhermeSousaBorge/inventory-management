package br.com.easyinventory.audit;

import java.time.ZonedDateTime;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.easyinventory.shared.audit.AuditAction;
import br.com.easyinventory.shared.audit.AuditEntity;

/**
 * Acesso à tabela audit_log. Só insere e lê.
 *
 * Os filtros opcionais seguem o padrão "(:x is null or campo = :x)". O período chega
 * sempre preenchido (DateRange), pelo mesmo motivo explicado em StockMovementRepository:
 * data nula como parâmetro confunde o driver do Postgres.
 */
public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {

    @Query("""
            select a from AuditLog a
            where (:userId is null or a.userId = :userId)
              and (:entityType is null or a.entityType = :entityType)
              and (:entityId is null or a.entityId = :entityId)
              and (:action is null or a.action = :action)
              and a.occurredAt >= :from
              and a.occurredAt < :to
            """)
    Page<AuditLog> search(@Param("userId") UUID userId, @Param("entityType") AuditEntity entityType,
            @Param("entityId") UUID entityId, @Param("action") AuditAction action, @Param("from") ZonedDateTime from,
            @Param("to") ZonedDateTime to, Pageable pageable);
}
