package br.com.easyinventory.users;

import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import br.com.easyinventory.shared.domain.Email;
import br.com.easyinventory.shared.domain.Texts;
import br.com.easyinventory.shared.error.InvalidDataException;
import br.com.easyinventory.shared.security.Role;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

/**
 * Quem pode entrar no sistema. Sem setters: o estado só muda pelos métodos de regra.
 *
 * As unidades do usuário ficam como um conjunto de ids (user_units), e não como uma
 * lista de entidades Unit. Assim o módulo users não depende das entidades do módulo
 * units; quem confere se as unidades existem e estão ativas é o UnitService.
 */
@Entity
@Table(name = "users")
public class User {

    static final int NAME_MAX_LENGTH = 120;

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

    /**
     * @ElementCollection: uma tabela auxiliar só com valores simples (aqui, UUID).
     * @BatchSize: numa lista de 20 usuários, o Hibernate carrega as unidades de todos
     * numa consulta só (WHERE user_id IN (...)), em vez de uma por usuário (o "N+1").
     */
    @ElementCollection
    @CollectionTable(name = "user_units", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "unit_id", nullable = false)
    @BatchSize(size = 100)
    private Set<UUID> unitIds = new HashSet<>();

    /** A pessoa quer receber o resumo diário do estoque por e-mail (F5)? Começa ligado. */
    @Column(nullable = false)
    private boolean stockSummaryEnabled = true;

    @CreationTimestamp
    private ZonedDateTime createdAt;

    @UpdateTimestamp
    private ZonedDateTime updatedAt;

    protected User() {
        // exigido pelo JPA
    }

    private User(String name, Email email, Role role, Set<UUID> unitIds, String passwordHash) {
        this.id = UUID.randomUUID();
        this.status = UserStatus.ACTIVE;
        changePassword(passwordHash);
        update(name, email, role, unitIds);
    }

    /**
     * Cria um usuário ativo. Recebe o hash, nunca a senha: quem codifica é o PasswordEncoder.
     * Gerente e atendente precisam de pelo menos uma unidade; o admin não tem nenhuma.
     */
    public static User create(String name, Email email, Role role, Set<UUID> unitIds, String passwordHash) {
        return new User(name, email, role, unitIds, passwordHash);
    }

    /** Atalho para o admin, que não tem unidades. */
    public static User createAdmin(String name, Email email, String passwordHash) {
        return new User(name, email, Role.ADMIN, Set.of(), passwordHash);
    }

    /** Edição feita pelo admin. A regra de unidades por perfil vale aqui também. */
    public void update(String name, Email email, Role role, Set<UUID> unitIds) {
        if (email == null) {
            throw new InvalidDataException("O e-mail não pode ser vazio", "INVALID_EMAIL");
        }
        if (role == null) {
            throw new InvalidDataException("O perfil não pode ser vazio", "INVALID_ROLE");
        }
        this.name = Texts.required(name, NAME_MAX_LENGTH, "O nome", "INVALID_USER_NAME");
        this.email = email;
        this.role = role;
        assignUnits(unitIds);
    }

    public void changePassword(String passwordHash) {
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new InvalidDataException("A senha não pode ser vazia", "INVALID_PASSWORD");
        }
        this.passwordHash = passwordHash;
    }

    public void deactivate() {
        this.status = UserStatus.INACTIVE;
    }

    public void activate() {
        this.status = UserStatus.ACTIVE;
    }

    public void chooseStockSummary(boolean enabled) {
        this.stockSummaryEnabled = enabled;
    }

    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    /**
     * Admin enxerga todas as unidades, então o vínculo dele fica vazio (mesmo que venha
     * algo na requisição). Os outros perfis sem unidade não conseguiriam fazer nada.
     *
     * clear() + addAll() em vez de trocar o Set: o Hibernate acompanha a coleção que ele
     * mesmo carregou; trocar a referência o obrigaria a apagar e regravar tudo.
     */
    private void assignUnits(Set<UUID> requested) {
        unitIds.clear();
        if (role == Role.ADMIN) {
            return;
        }
        if (requested == null || requested.isEmpty()) {
            throw new InvalidDataException("Gerente e atendente precisam de pelo menos uma unidade",
                    "USER_UNITS_REQUIRED");
        }
        unitIds.addAll(requested);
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

    /** Cópia só de leitura: ninguém de fora altera o vínculo sem passar por update(). */
    public Set<UUID> getUnitIds() {
        return Set.copyOf(unitIds);
    }

    public boolean isStockSummaryEnabled() {
        return stockSummaryEnabled;
    }

    public ZonedDateTime getCreatedAt() {
        return createdAt;
    }

    public ZonedDateTime getUpdatedAt() {
        return updatedAt;
    }
}
