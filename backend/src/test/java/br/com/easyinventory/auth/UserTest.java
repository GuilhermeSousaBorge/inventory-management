package br.com.easyinventory.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import br.com.easyinventory.shared.domain.Email;
import br.com.easyinventory.shared.error.InvalidDataException;

/**
 * Regras da entidade User, sem banco nem Spring.
 */
class UserTest {

    private static final Email EMAIL = new Email("ana@pizzaria.com");

    @Test
    void nasceAtivoComNomeSemEspacosNasPontas() {
        User user = User.create("  Ana  ", EMAIL, Role.MANAGER, "hash");

        assertThat(user.getId()).isNotNull();
        assertThat(user.getName()).isEqualTo("Ana");
        assertThat(user.isActive()).isTrue();
    }

    @Test
    void desativar() {
        User user = User.create("Ana", EMAIL, Role.ATTENDANT, "hash");

        user.deactivate();

        assertThat(user.isActive()).isFalse();
        assertThat(user.getStatus()).isEqualTo(UserStatus.INACTIVE);
    }

    @Test
    void recusaNomeVazioOuLongo() {
        assertThatThrownBy(() -> User.create(" ", EMAIL, Role.ADMIN, "hash"))
                .isInstanceOf(InvalidDataException.class);
        assertThatThrownBy(() -> User.create("a".repeat(121), EMAIL, Role.ADMIN, "hash"))
                .isInstanceOf(InvalidDataException.class);
    }

    @Test
    void recusaCamposObrigatoriosNulos() {
        assertThatThrownBy(() -> User.create("Ana", null, Role.ADMIN, "hash")).isInstanceOf(InvalidDataException.class);
        assertThatThrownBy(() -> User.create("Ana", EMAIL, null, "hash")).isInstanceOf(InvalidDataException.class);
        assertThatThrownBy(() -> User.create("Ana", EMAIL, Role.ADMIN, "")).isInstanceOf(InvalidDataException.class);
    }
}
