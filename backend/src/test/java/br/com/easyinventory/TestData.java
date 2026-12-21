package br.com.easyinventory;

import java.util.Set;
import java.util.UUID;

import org.springframework.boot.test.context.TestComponent;
import org.springframework.security.crypto.password.PasswordEncoder;

import br.com.easyinventory.auth.TokenService;
import br.com.easyinventory.shared.domain.Email;
import br.com.easyinventory.shared.security.Role;
import br.com.easyinventory.units.Unit;
import br.com.easyinventory.units.UnitRepository;
import br.com.easyinventory.users.User;
import br.com.easyinventory.users.UserRepository;
import jakarta.servlet.http.Cookie;

/**
 * Monta os dados que quase todo teste de integração precisa: unidades, usuários de cada
 * perfil e o cookie de sessão para chamar a API como aquele usuário.
 *
 * @TestComponent: não é achado pelo scan automático; entra só pelo @Import do
 * @IntegrationTest. Os nomes de unidade levam um sufixo aleatório porque alguns testes
 * não usam @Transactional e o nome é único no banco.
 */
@TestComponent
public class TestData {

    public static final String PASSWORD = "senha-forte-123";

    private final UserRepository userRepository;
    private final UnitRepository unitRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public TestData(UserRepository userRepository, UnitRepository unitRepository, PasswordEncoder passwordEncoder,
            TokenService tokenService) {
        this.userRepository = userRepository;
        this.unitRepository = unitRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    public Unit unit(String name) {
        return unitRepository.save(Unit.create(name + " " + UUID.randomUUID().toString().substring(0, 8), null));
    }

    /** Usuário ativo. Gerente ou atendente sem unidade informada ganha uma unidade nova. */
    public User user(String email, Role role, UUID... unitIds) {
        Set<UUID> units = Set.of(unitIds);
        if (role != Role.ADMIN && units.isEmpty()) {
            units = Set.of(unit("Unidade").getId());
        }
        return userRepository.save(User.create("Ana Souza", new Email(email), role, units,
                passwordEncoder.encode(PASSWORD)));
    }

    public User admin(String email) {
        return user(email, Role.ADMIN);
    }

    /** Cookie access_token válido para o usuário, sem passar pelo login (mais rápido). */
    public Cookie sessionOf(User user) {
        return new Cookie("access_token", tokenService.createAccessToken(user.getId()));
    }
}
