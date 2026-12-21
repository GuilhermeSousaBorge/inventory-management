package br.com.easyinventory.auth;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Acesso à tabela refresh_tokens. A busca é sempre pelo hash, nunca pelo valor do cookie.
 */
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    List<RefreshToken> findAllByFamilyId(UUID familyId);

    /** Sessões ainda não revogadas de um usuário (as vencidas também; revogar de novo não faz mal). */
    List<RefreshToken> findAllByUserIdAndRevokedAtIsNull(UUID userId);
}
