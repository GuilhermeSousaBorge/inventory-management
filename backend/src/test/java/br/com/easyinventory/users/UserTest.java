package br.com.easyinventory.users;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.easyinventory.shared.domain.Email;
import br.com.easyinventory.shared.error.InvalidDataException;
import br.com.easyinventory.shared.security.Role;

/**
 * Regras da entidade User, sem banco nem Spring.
 */
class UserTest {

    private static final Email EMAIL = new Email("ana@pizzaria.com");
    private static final Set<UUID> ONE_UNIT = Set.of(UUID.randomUUID());

    @Test
    void nasceAtivoComNomeSemEspacosNasPontas() {
        User user = User.create("  Ana  ", EMAIL, Role.MANAGER, ONE_UNIT, "hash");

        assertThat(user.getId()).isNotNull();
        assertThat(user.getName()).isEqualTo("Ana");
        assertThat(user.isActive()).isTrue();
        assertThat(user.getUnitIds()).isEqualTo(ONE_UNIT);
    }

    @Test
    void desativarEReativar() {
        User user = User.create("Ana", EMAIL, Role.ATTENDANT, ONE_UNIT, "hash");

        user.deactivate();
        assertThat(user.isActive()).isFalse();
        assertThat(user.getStatus()).isEqualTo(UserStatus.INACTIVE);

        user.activate();
        assertThat(user.isActive()).isTrue();
    }

    @Test
    void gerenteEAtendentePrecisamDeUnidade() {
        assertThatThrownBy(() -> User.create("Ana", EMAIL, Role.MANAGER, Set.of(), "hash"))
                .isInstanceOf(InvalidDataException.class)
                .hasFieldOrPropertyWithValue("code", "USER_UNITS_REQUIRED");
        assertThatThrownBy(() -> User.create("Ana", EMAIL, Role.ATTENDANT, null, "hash"))
                .isInstanceOf(InvalidDataException.class);
    }

    @Test
    void adminNuncaGuardaUnidades() {
        User admin = User.create("Ana", EMAIL, Role.ADMIN, ONE_UNIT, "hash");

        assertThat(admin.getUnitIds()).isEmpty();
    }

    @Test
    void virarAdminLimpaAsUnidades() {
        User user = User.create("Ana", EMAIL, Role.MANAGER, ONE_UNIT, "hash");

        user.update("Ana", EMAIL, Role.ADMIN, ONE_UNIT);

        assertThat(user.getRole()).isEqualTo(Role.ADMIN);
        assertThat(user.getUnitIds()).isEmpty();
    }

    @Test
    void recusaNomeVazioOuLongo() {
        assertThatThrownBy(() -> User.createAdmin(" ", EMAIL, "hash"))
                .isInstanceOf(InvalidDataException.class);
        assertThatThrownBy(() -> User.createAdmin("a".repeat(121), EMAIL, "hash"))
                .isInstanceOf(InvalidDataException.class);
    }

    @Test
    void recusaCamposObrigatoriosNulos() {
        assertThatThrownBy(() -> User.createAdmin("Ana", null, "hash")).isInstanceOf(InvalidDataException.class);
        assertThatThrownBy(() -> User.create("Ana", EMAIL, null, ONE_UNIT, "hash"))
                .isInstanceOf(InvalidDataException.class);
        assertThatThrownBy(() -> User.createAdmin("Ana", EMAIL, "")).isInstanceOf(InvalidDataException.class);
    }
}
