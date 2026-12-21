package br.com.easyinventory.audit;

import java.util.UUID;

import org.springframework.context.event.EventListener;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import br.com.easyinventory.shared.audit.AuditEvent;
import br.com.easyinventory.shared.security.CurrentUser;

/**
 * Escuta os AuditEvent publicados pelos services e manda gravar.
 *
 * @EventListener (e não @TransactionalEventListener): roda na hora, na mesma thread e
 * na mesma transação de quem publicou. Assim a auditoria e a mudança são gravadas
 * juntas ou não são gravadas. Um @TransactionalEventListener(AFTER_COMMIT) gravaria
 * depois do commit, numa transação nova, e uma falha ali deixaria a mudança sem registro.
 *
 * Quem fez: o evento pode dizer (login); se não diz, é a pessoa da requisição, que o
 * Spring Security guarda no SecurityContext durante a requisição inteira. Isso poupa
 * cada service de receber o CurrentUser só para repassar à auditoria.
 */
@Component
class AuditListener {

    private final AuditService auditService;

    AuditListener(AuditService auditService) {
        this.auditService = auditService;
    }

    @EventListener
    void on(AuditEvent event) {
        auditService.record(event, actorOf(event));
    }

    private static UUID actorOf(AuditEvent event) {
        if (event.actorId() != null) {
            return event.actorId();
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof CurrentUser user) {
            return user.id();
        }
        return null;
    }
}
