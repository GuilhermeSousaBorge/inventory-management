package br.com.easyinventory.users;

import java.util.UUID;

/**
 * Referência curta a um usuário (id e nome), para mostrar "quem fez" num movimento ou
 * numa compra sem mandar o cadastro inteiro (e sem o e-mail).
 */
public record UserSummary(UUID id, String name) {

    static UserSummary from(User user) {
        return new UserSummary(user.getId(), user.getName());
    }
}
