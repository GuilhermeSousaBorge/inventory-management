package br.com.easyinventory.auth;

import java.time.ZonedDateTime;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import br.com.easyinventory.shared.domain.Email;
import br.com.easyinventory.shared.error.InvalidDataException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Quem pode entrar no sistema. Sem setters: o estado só muda pelos métodos de regra.
 */
@Entity
@Table(name = "users")
public class User {

    private static final int NAME_MAX_LENGTH = 120;

    @Id
    private UUID id;

    @Column(nullable = false, length = NAME_MAX_LENGTH)
    private String name;

    @Column(nullable = false, length = 254)
    private Email email;

    @Column(nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserStatus status;

    @CreationTimestamp
    private ZonedDateTime createdAt;

    @UpdateTimestamp
    private ZonedDateTime updatedAt;

    protected User() {
        // exigido pelo JPA
    }

    private User(String name, Email email, Role role, String passwordHash) {
        if (name == null || name.isBlank()) {
            throw new InvalidDataException("O nome não pode ser vazio", "INVALID_USER_NAME");
        }
        if (name.trim().length() > NAME_MAX_LENGTH) {
            throw new InvalidDataException("O nome não pode ter mais de 120 caracteres", "INVALID_USER_NAME");
        }
        if (email == null) {
            throw new InvalidDataException("O e-mail não pode ser vazio", "INVALID_EMAIL");
        }
        if (role == null) {
            throw new InvalidDataException("O perfil não pode ser vazio", "INVALID_ROLE");
        }
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new InvalidDataException("A senha não pode ser vazia", "INVALID_PASSWORD");
        }
        this.id = UUID.randomUUID();
        this.name = name.trim();
        this.email = email;
        this.role = role;
        this.passwordHash = passwordHash;
        this.status = UserStatus.ACTIVE;
    }

    /** Cria um usuário ativo. Recebe o hash, nunca a senha: quem codifica é o PasswordEncoder. */
    public static User create(String name, Email email, Role role, String passwordHash) {
        return new User(name, email, role, passwordHash);
    }

    public void deactivate() {
        this.status = UserStatus.INACTIVE;
    }

    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Email getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public UserStatus getStatus() {
        return status;
    }

    public ZonedDateTime getCreatedAt() {
        return createdAt;
    }

    public ZonedDateTime getUpdatedAt() {
        return updatedAt;
    }
}
