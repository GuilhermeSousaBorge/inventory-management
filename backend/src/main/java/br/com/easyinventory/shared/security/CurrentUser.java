package br.com.easyinventory.shared.security;

import java.util.Set;
import java.util.UUID;

/**
 * Quem está fazendo a requisição, montado a partir do banco a cada chamada (ADR 009).
 *
 * Os controllers recebem este objeto com @AuthenticationPrincipal e o repassam ao
 * service, que decide o que a pessoa pode ver. Assim nenhum service precisa conhecer
 * JWT, cookie ou Spring Security.
 *
 * @param unitIds unidades a que o usuário está vinculado; vazio para o admin, que enxerga todas
 */
public record CurrentUser(UUID id, Role role, Set<UUID> unitIds) {

    public CurrentUser {
        unitIds = Set.copyOf(unitIds);
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    /** Regra do escopo por unidade (ADR 001 e 007): admin acessa todas; os demais, só as suas. */
    public boolean canAccessUnit(UUID unitId) {
        if (isAdmin()) {
            return true;
        }
        return unitIds.contains(unitId);
    }
}
