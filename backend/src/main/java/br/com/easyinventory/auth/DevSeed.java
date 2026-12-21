package br.com.easyinventory.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.shared.domain.Email;

/**
 * Só em dev: cria o admin inicial para conseguir entrar no sistema.
 * Em produção o primeiro admin é criado por um procedimento documentado, nunca por migração com senha.
 */
@Component
@Profile("dev")
public class DevSeed implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String name;
    private final Email email;
    private final String password;

    public DevSeed(UserRepository userRepository, PasswordEncoder passwordEncoder,
            @Value("${app.seed.admin.name}") String name,
            @Value("${app.seed.admin.email}") String email,
            @Value("${app.seed.admin.password}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.name = name;
        this.email = new Email(email);
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.existsByEmail(email)) {
            return;
        }
        userRepository.save(User.create(name, email, Role.ADMIN, passwordEncoder.encode(password)));
    }
}
