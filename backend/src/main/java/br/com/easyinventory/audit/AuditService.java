package br.com.easyinventory.audit;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.audit.AuditEntryResponse.Names;
import br.com.easyinventory.shared.api.PageResponse;
import br.com.easyinventory.shared.audit.AuditAction;
import br.com.easyinventory.shared.audit.AuditEntity;
import br.com.easyinventory.shared.audit.AuditEvent;
import br.com.easyinventory.shared.time.DateRange;
import br.com.easyinventory.units.UnitService;
import br.com.easyinventory.users.UserService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Grava e consulta a auditoria (ADR 014).
 *
 * Gravar: recebe o AuditEvent (via AuditListener), transforma before/after em JSON com o
 * ObjectMapper do Spring (o mesmo que monta as respostas da API, então o JSON é igual ao
 * que a tela vê) e guarda só o que mudou.
 *
 * Consultar: só o admin (o controller garante). Nomes de usuários e unidades vêm em lote,
 * uma consulta por tipo para a página toda, como nas outras listas.
 */
@Service
public class AuditService {

    private final AuditLogRepository repository;
    private final ObjectMapper objectMapper;
    private final UserService userService;
    private final UnitService unitService;
    private final Clock clock;

    public AuditService(AuditLogRepository repository, ObjectMapper objectMapper, UserService userService,
            UnitService unitService, Clock clock) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.userService = userService;
        this.unitService = unitService;
        this.clock = clock;
    }

    /**
     * Propagation.MANDATORY: o registro precisa entrar na transação de quem fez a ação.
     * Sem transação aberta, o Spring recusa, em vez de gravar a auditoria sozinha e deixar
     * ela dizer que algo aconteceu quando a operação falhou.
     *
     * @param actorId quem fez (o AuditListener já resolveu a pessoa logada)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(AuditEvent event, UUID actorId) {
        JsonNode before = toJson(event.before());
        JsonNode after = toJson(event.after());
        String changes = AuditChanges.between(before, after).toString();
        repository.save(AuditLog.record(new AuditLog.Entry(actorId, event.action(), event.entity(),
                event.entityId(), event.unitId(), event.label(), changes), ZonedDateTime.now(clock)));
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditEntryResponse> list(UUID userId, AuditEntity entityType, UUID entityId,
            AuditAction action, LocalDate from, LocalDate to, Pageable pageable) {
        DateRange period = DateRange.of(from, to, clock);
        Page<AuditLog> page = repository.search(userId, entityType, entityId, action, period.start(), period.end(),
                pageable);
        Names names = namesFor(page.getContent());
        return PageResponse.from(page, log -> AuditEntryResponse.from(log, names, readChanges(log)));
    }

    // ---------- apoio ----------

    private JsonNode toJson(Object state) {
        if (state == null) {
            return null;
        }
        return objectMapper.valueToTree(state);
    }

    private Map<String, AuditEntryResponse.AuditChange> readChanges(AuditLog log) {
        JsonNode node = objectMapper.readTree(log.getChanges());
        return node.properties().stream().collect(Collectors.toMap(Map.Entry::getKey,
                property -> new AuditEntryResponse.AuditChange(property.getValue().get("before"),
                        property.getValue().get("after")),
                (first, second) -> first, java.util.LinkedHashMap::new));
    }

    private Names namesFor(List<AuditLog> logs) {
        return new Names(userService.summaries(idsOf(logs, AuditLog::getUserId)),
                unitService.summaries(idsOf(logs, AuditLog::getUnitId)));
    }

    private static Set<UUID> idsOf(List<AuditLog> logs, Function<AuditLog, UUID> getter) {
        return logs.stream().map(getter).filter(Objects::nonNull).collect(Collectors.toCollection(HashSet::new));
    }
}
