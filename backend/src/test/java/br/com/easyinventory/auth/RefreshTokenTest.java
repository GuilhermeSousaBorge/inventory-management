package br.com.easyinventory.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.ZonedDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;

/**
 * Regras da entidade RefreshToken (rotação, revogação, validade), sem banco nem Spring.
 */
class RefreshTokenTest {

    private final UUID userId = UUID.randomUUID();

    @Test
    void rotacionarRevogaOAtualEMantemAFamilia() {
        RefreshToken first = RefreshToken.issue(userId, "hash-1", ZonedDateTime.now().plusDays(1));

        RefreshToken next = first.rotate("hash-2", ZonedDateTime.now().plusDays(1));

        assertThat(first.isRevoked()).isTrue();
        assertThat(next.isRevoked()).isFalse();
        assertThat(next.getFamilyId()).isEqualTo(first.getFamilyId());
        assertThat(next.getId()).isNotEqualTo(first.getId());
    }

    @Test
    void revogarDuasVezesMantemADataDaPrimeira() {
        RefreshToken token = RefreshToken.issue(userId, "hash", ZonedDateTime.now().plusDays(1));
        token.revoke();
        ZonedDateTime firstRevocation = token.getRevokedAt();

        token.revoke();

        assertThat(token.getRevokedAt()).isEqualTo(firstRevocation);
    }

    @Test
    void venceQuandoPassaDaValidade() {
        RefreshToken token = RefreshToken.issue(userId, "hash", ZonedDateTime.now().minusSeconds(1));

        assertThat(token.isExpired()).isTrue();
    }
}
