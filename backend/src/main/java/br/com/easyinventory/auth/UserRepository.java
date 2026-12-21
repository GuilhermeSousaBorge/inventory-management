package br.com.easyinventory.auth;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.easyinventory.shared.domain.Email;

/**
 * Acesso à tabela users. O Spring Data gera a consulta pelo nome do método:
 * findByEmail vira "SELECT ... WHERE email = ?".
 */
public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(Email email);

    boolean existsByEmail(Email email);
}
