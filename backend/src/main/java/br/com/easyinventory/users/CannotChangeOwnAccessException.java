package br.com.easyinventory.users;

import br.com.easyinventory.shared.error.BusinessRuleException;

/**
 * O admin tentou desativar a si mesmo ou mudar o próprio perfil. Barrado para a
 * pizzaria nunca ficar sem ninguém que consiga gerenciar usuários.
 */
class CannotChangeOwnAccessException extends BusinessRuleException {

    CannotChangeOwnAccessException(String message) {
        super(message, "CANNOT_CHANGE_OWN_ACCESS");
    }
}
