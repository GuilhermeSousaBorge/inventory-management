package br.com.easyinventory.audit;

import java.time.ZonedDateTime;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import br.com.easyinventory.shared.audit.AuditAction;
import br.com.easyinventory.shared.audit.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Uma linha da auditoria: quem fez o quê, em qual registro e quando (ADR 014).
 *
 * Só é criada, nunca editada nem apagada, como os movimentos de estoque: por isso não
 * tem método que mude estado. A tabela não tem chave estrangeira para os registros
 * auditados (entity_id), porque ela aponta para tabelas diferentes conforme o tipo.
 */
@Entity
@Table(name = "audit_log")
public class AuditLog {

    static final int LABEL_MAX_LENGTH = 255;

    @Id
    private UUID id;

    @Column(nullable = false)
    private ZonedDateTime occurredAt;

    /** Quem fez; null só num login recusado (ninguém entrou). */
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AuditAction action;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AuditEntity entityType;

    private UUID entityId;

    private UUID unitId;

    private String label;

    /**
     * O que mudou, em JSON: {"campo": {"before": ..., "after": ...}}. Coluna jsonb no
     * Postgres; @JdbcTypeCode(SqlTypes.JSON) diz ao Hibernate para mandar o texto como
     * JSON, e não como varchar (o Postgres recusaria).
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private String changes;

    protected AuditLog() {
        // exigido pelo JPA
    }

    static AuditLog record(Entry entry, ZonedDateTime when) {
        AuditLog log = new AuditLog();
        log.id = UUID.randomUUID();
        log.occurredAt = when;
        log.userId = entry.userId();
        log.action = entry.action();
        log.entityType = entry.entityType();
        log.entityId = entry.entityId();
        log.unitId = entry.unitId();
        log.label = truncated(entry.label());
        log.changes = entry.changes();
        return log;
    }

    /** O rótulo pode ser o e-mail digitado num login, de qualquer tamanho; a coluna guarda 255. */
    private static String truncated(String label) {
        if (label == null || label.length() <= LABEL_MAX_LENGTH) {
            return label;
        }
        return label.substring(0, LABEL_MAX_LENGTH);
    }

    public UUID getId() {
        return id;
    }

    public ZonedDateTime getOccurredAt() {
        return occurredAt;
    }

    public UUID getUserId() {
        return userId;
    }

    public AuditAction getAction() {
        return action;
    }

    public AuditEntity getEntityType() {
        return entityType;
    }

    public UUID getEntityId() {
        return entityId;
    }

    public UUID getUnitId() {
        return unitId;
    }

    public String getLabel() {
        return label;
    }

    public String getChanges() {
        return changes;
    }

    /** Os dados de uma linha nova, já com as mudanças em JSON. */
    record Entry(UUID userId, AuditAction action, AuditEntity entityType, UUID entityId, UUID unitId, String label,
            String changes) {
    }
}
