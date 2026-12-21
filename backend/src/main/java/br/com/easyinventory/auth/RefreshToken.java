package br.com.easyinventory.auth;

import java.time.ZonedDateTime;
import java.util.Objects;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Refresh token opaco e rotativo (ADR 004). Guarda só o hash; o valor de verdade
 * existe apenas no cookie do navegador. Cada troca gera um token novo da mesma família.
 */
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID userId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 64)
    private String tokenHash;

    @Column(nullable = false)
    private UUID familyId;

    @Column(nullable = false)
    private ZonedDateTime expiresAt;

    private ZonedDateTime revokedAt;

    @CreationTimestamp
    @Column(nullable = false)
    private ZonedDateTime createdAt;

    protected RefreshToken() {
        // exigido pelo JPA
    }

    private RefreshToken(UUID userId, String tokenHash, ZonedDateTime expiresAt, UUID familyId) {
        this.id = UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId, "userId");
        this.tokenHash = Objects.requireNonNull(tokenHash, "tokenHash");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
        this.familyId = Objects.requireNonNull(familyId, "familyId");
    }

    /** Primeiro token de uma sessão (login): começa uma família nova. */
    public static RefreshToken issue(UUID userId, String tokenHash, ZonedDateTime expiresAt) {
        return new RefreshToken(userId, tokenHash, expiresAt, UUID.randomUUID());
    }

    /** Revoga este token e devolve o próximo da mesma família. */
    public RefreshToken rotate(String newTokenHash, ZonedDateTime expiresAt) {
        revoke();
        return new RefreshToken(userId, newTokenHash, expiresAt, familyId);
    }

    public void revoke() {
        if (revokedAt != null) {
            return;
        }
        revokedAt = ZonedDateTime.now();
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isExpired() {
        return expiresAt.isBefore(ZonedDateTime.now());
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public UUID getFamilyId() {
        return familyId;
    }

    public ZonedDateTime getExpiresAt() {
        return expiresAt;
    }

    public ZonedDateTime getRevokedAt() {
        return revokedAt;
    }
}
