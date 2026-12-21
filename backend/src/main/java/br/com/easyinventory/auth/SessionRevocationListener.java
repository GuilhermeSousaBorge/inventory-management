package br.com.easyinventory.auth;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import br.com.easyinventory.users.UserAccessRevokedEvent;

/**
 * Quando o módulo users avisa que o acesso de alguém mudou (desativado, perfil trocado,
 * senha redefinida), revoga todos os refresh tokens dele. Junto com a checagem do
 * usuário a cada requisição (CurrentUserConverter), a pessoa perde o acesso na hora.
 *
 * Carrega os tokens e chama revoke() em cada um, em vez de um UPDATE em massa: um UPDATE
 * direto no banco passaria por fora do contexto do JPA, e entidades já carregadas nesta
 * transação continuariam com o valor antigo. Um usuário tem poucas sessões, então o
 * custo é pequeno.
 *
 * @EventListener comum (não @TransactionalEventListener) roda na mesma transação de
 * quem publicou: a desativação e a revogação são gravadas juntas ou nenhuma é.
 */
@Component
class SessionRevocationListener {

    private final RefreshTokenRepository refreshTokenRepository;

    SessionRevocationListener(RefreshTokenRepository refreshTokenRepository) {
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @EventListener
    void on(UserAccessRevokedEvent event) {
        refreshTokenRepository.findAllByUserIdAndRevokedAtIsNull(event.userId()).forEach(RefreshToken::revoke);
    }
}
