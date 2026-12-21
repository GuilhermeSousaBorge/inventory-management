package br.com.easyinventory.units;

import java.time.ZonedDateTime;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import br.com.easyinventory.shared.domain.Texts;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Uma loja física da pizzaria (ADR 001). Estoque, compras e pedidos são sempre de uma unidade.
 * Nunca é apagada, só desativada, porque o histórico aponta para ela.
 */
@Entity
@Table(name = "units")
public class Unit {

    static final int NAME_MAX_LENGTH = 120;
    static final int ADDRESS_MAX_LENGTH = 255;

    @Id
    private UUID id;

    @Column(nullable = false, length = NAME_MAX_LENGTH)
    private String name;

    @Column(length = ADDRESS_MAX_LENGTH)
    private String address;

    @Column(nullable = false)
    private boolean active;

    @CreationTimestamp
    private ZonedDateTime createdAt;

    @UpdateTimestamp
    private ZonedDateTime updatedAt;

    protected Unit() {
        // exigido pelo JPA
    }

    private Unit(String name, String address) {
        this.id = UUID.randomUUID();
        this.active = true;
        update(name, address);
    }

    public static Unit create(String name, String address) {
        return new Unit(name, address);
    }

    /** Edição completa: os mesmos campos e regras da criação. */
    public void update(String name, String address) {
        this.name = Texts.required(name, NAME_MAX_LENGTH, "O nome", "INVALID_UNIT_NAME");
        this.address = Texts.optional(address, ADDRESS_MAX_LENGTH, "O endereço", "INVALID_UNIT_ADDRESS");
    }

    public void deactivate() {
        this.active = false;
    }

    public void activate() {
        this.active = true;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    public boolean isActive() {
        return active;
    }
}
