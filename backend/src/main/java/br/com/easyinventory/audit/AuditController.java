package br.com.easyinventory.audit;

import java.time.LocalDate;
import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.easyinventory.shared.api.PageResponse;
import br.com.easyinventory.shared.audit.AuditAction;
import br.com.easyinventory.shared.audit.AuditEntity;

/**
 * Consulta da auditoria, só para o admin (decisão da F4). Não há rota de escrita: a
 * auditoria é gravada pelos próprios services, por evento, e nunca é editada nem apagada.
 */
@RestController
@RequestMapping("/api/audit")
@PreAuthorize("hasRole('ADMIN')")
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    /**
     * @param userId   só o que esta pessoa fez
     * @param entityId histórico de um registro (com entityType)
     * @param from     primeiro dia, inclusive (padrão: 30 dias antes de to)
     * @param to       último dia, inclusive (padrão: hoje)
     */
    @GetMapping
    public PageResponse<AuditEntryResponse> list(@RequestParam(required = false) UUID userId,
            @RequestParam(required = false) AuditEntity entityType,
            @RequestParam(required = false) UUID entityId,
            @RequestParam(required = false) AuditAction action,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @ParameterObject @PageableDefault(sort = "occurredAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return auditService.list(userId, entityType, entityId, action, from, to, pageable);
    }
}
