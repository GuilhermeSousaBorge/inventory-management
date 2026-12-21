package br.com.easyinventory.users;

import br.com.easyinventory.shared.domain.Email;
import br.com.easyinventory.shared.security.CurrentUser;

/**
 * Quem recebe o resumo diário do estoque: para onde mandar e o alcance da pessoa (perfil e
 * unidades), que decide o que entra no resumo dela.
 */
public record StockSummaryRecipient(CurrentUser user, String name, Email email) {
}
