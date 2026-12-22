package br.com.easyinventory.users;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.easyinventory.shared.domain.Email;
import br.com.easyinventory.shared.security.Role;

/**
 * Acesso à tabela users. O Spring Data gera a consulta pelo nome do método:
 * findByEmail vira "SELECT ... WHERE email = ?".
 */
public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(Email email);

    boolean existsByEmail(Email email);

    boolean existsByEmailAndIdNot(Email email, UUID id);

    /**
     * Roda em toda requisição autenticada (ADR 009). @EntityGraph traz as unidades no
     * mesmo SELECT (LEFT JOIN), em vez de uma segunda consulta.
     */
    @EntityGraph(attributePaths = "unitIds")
    Optional<User> findWithUnitsById(UUID id);

    /**
     * Busca por nome ou e-mail. "cast(u.email as String)" porque o campo é do tipo Email
     * (com converter), e lower() precisa de texto.
     */
    @Query("""
            select u from User u
            where (lower(u.name) like :pattern or lower(cast(u.email as String)) like :pattern)
              and (:status is null or u.status = :status)
            """)
    Page<User> search(@Param("pattern") String pattern, @Param("status") UserStatus status, Pageable pageable);

    /** Quem recebe o resumo diário do estoque (F5): ativo, do perfil certo e com o aviso ligado. */
    @EntityGraph(attributePaths = "unitIds")
    @Query("""
            select u from User u
            where u.status = br.com.easyinventory.users.UserStatus.ACTIVE
              and u.stockSummaryEnabled = true
              and u.role in :roles
            """)
    List<User> findStockSummaryRecipients(@Param("roles") Collection<Role> roles);
}
