package br.com.easyinventory.audit;

import java.time.ZonedDateTime;
import java.util.Map;
import java.util.UUID;

import br.com.easyinventory.shared.audit.AuditAction;
import br.com.easyinventory.shared.audit.AuditEntity;
import br.com.easyinventory.units.UnitSummary;
import br.com.easyinventory.users.UserSummary;
import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.JsonNode;

/**
 * Uma linha da auditoria como sai na API.
 *
 * @param user    quem fez; null num login recusado
 * @param label   nome do registro no momento da ação ("Mussarela", o e-mail do login)
 * @param changes campos que mudaram, cada um com o valor antes e depois. Vazio quando a
 *                ação se explica sozinha (desativar, receber compra, login)
 */
public record AuditEntryResponse(UUID id, ZonedDateTime occurredAt, @Schema(nullable = true) UserSummary user,
        AuditAction action, AuditEntity entityType, @Schema(nullable = true) UUID entityId,
        @Schema(nullable = true) UnitSummary unit, @Schema(nullable = true) String label,
        Map<String, AuditChange> changes) {

    static AuditEntryResponse from(AuditLog log, Names names, Map<String, AuditChange> changes) {
        return new AuditEntryResponse(log.getId(), log.getOccurredAt(), lookup(names.users(), log.getUserId()),
                log.getAction(), log.getEntityType(), log.getEntityId(), lookup(names.units(), log.getUnitId()),
                log.getLabel(), changes);
    }

    private static <T> T lookup(Map<UUID, T> map, UUID id) {
        if (id == null) {
            return null;
        }
        return map.get(id);
    }

    /**
     * Valor antes e depois. São JSON genérico (texto, número, lista, objeto), porque cada
     * campo de cada registro tem um formato; a tela mostra como texto.
     */
    public record AuditChange(@Schema(nullable = true) JsonNode before,
            @Schema(nullable = true) JsonNode after) {
    }

    /** Os nomes de uma página, carregados em lote. */
    record Names(Map<UUID, UserSummary> users, Map<UUID, UnitSummary> units) {
    }
}
