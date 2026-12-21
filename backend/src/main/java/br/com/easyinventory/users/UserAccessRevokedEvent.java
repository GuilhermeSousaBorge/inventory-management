package br.com.easyinventory.users;

import java.util.UUID;

/**
 * Avisa que as sessões abertas de um usuário não valem mais: ele foi desativado,
 * mudou de perfil ou teve a senha redefinida pelo admin.
 *
 * Por que um evento e não uma chamada direta: quem guarda as sessões é o módulo auth,
 * e o auth já depende de users (login). Se users chamasse o auth, os dois dependeriam
 * um do outro. Com o evento, users só anuncia o fato e o auth reage
 * (SessionRevocationListener). O evento é síncrono e roda na mesma transação: se a
 * desativação falhar, a revogação também é desfeita.
 */
public record UserAccessRevokedEvent(UUID userId) {
}
