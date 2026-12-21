package br.com.easyinventory.users;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import br.com.easyinventory.shared.security.Role;
import br.com.easyinventory.units.UnitSummary;

/**
 * Como um usuário sai na API (login, /api/me e gestão de usuários).
 * Só os campos públicos: o hash da senha nunca sai.
 *
 * @param units unidades do vínculo, com nome; vazia para o admin
 * @param stockSummaryEnabled quer o resumo diário do estoque por e-mail (só vai para admin e gerente)
 */
public record UserResponse(UUID id, String name, String email, Role role, boolean active, List<UnitSummary> units,
        boolean stockSummaryEnabled) {

    /**
     * Recebe o mapa de nomes já carregado pelo service (uma consulta para a lista toda).
     * Ordena por nome para a tela não mudar de ordem a cada requisição.
     */
    static UserResponse from(User user, Map<UUID, UnitSummary> unitNames) {
        List<UnitSummary> units = user.getUnitIds().stream()
                .map(unitNames::get)
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(UnitSummary::name))
                .toList();
        return new UserResponse(user.getId(), user.getName(), user.getEmail().value(), user.getRole(),
                user.isActive(), units, user.isStockSummaryEnabled());
    }
}
