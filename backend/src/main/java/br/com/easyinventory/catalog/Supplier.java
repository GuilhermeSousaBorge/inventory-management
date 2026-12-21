package br.com.easyinventory.catalog;

import java.time.ZonedDateTime;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import br.com.easyinventory.shared.domain.Cnpj;
import br.com.easyinventory.shared.domain.Email;
import br.com.easyinventory.shared.domain.Texts;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Quem vende ingredientes para a pizzaria. CNPJ e e-mail são opcionais, mas quando
 * existem são tipos que já se validaram sozinhos (Cnpj, Email).
 */
@Entity
@Table(name = "suppliers")
public class Supplier {

    static final int NAME_MAX_LENGTH = 150;
    static final int CONTACT_MAX_LENGTH = 120;
    static final int PHONE_MAX_LENGTH = 20;

    @Id
    private UUID id;

    @Column(nullable = false, length = NAME_MAX_LENGTH)
    private String name;

    @Column(length = 14)
    private Cnpj cnpj;

    @Column(length = CONTACT_MAX_LENGTH)
    private String contactName;

    @Column(length = PHONE_MAX_LENGTH)
    private String phone;

    @Column(length = 254)
    private Email email;

    @Column(nullable = false)
    private boolean active;

    @CreationTimestamp
    private ZonedDateTime createdAt;

    @UpdateTimestamp
    private ZonedDateTime updatedAt;

    protected Supplier() {
        // exigido pelo JPA
    }

    private Supplier(SupplierData data) {
        this.id = UUID.randomUUID();
        this.active = true;
        update(data);
    }

    public static Supplier create(SupplierData data) {
        return new Supplier(data);
    }

    public void update(SupplierData data) {
        this.name = Texts.required(data.name(), NAME_MAX_LENGTH, "O nome", "INVALID_SUPPLIER_NAME");
        this.cnpj = data.cnpj();
        this.contactName = Texts.optional(data.contactName(), CONTACT_MAX_LENGTH, "O contato",
                "INVALID_SUPPLIER_CONTACT");
        this.phone = Texts.optional(data.phone(), PHONE_MAX_LENGTH, "O telefone", "INVALID_SUPPLIER_PHONE");
        this.email = data.email();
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

    public Cnpj getCnpj() {
        return cnpj;
    }

    public String getContactName() {
        return contactName;
    }

    public String getPhone() {
        return phone;
    }

    public Email getEmail() {
        return email;
    }

    public boolean isActive() {
        return active;
    }

    /**
     * Os campos do fornecedor já convertidos em tipos (Cnpj, Email). Com cinco campos, um
     * objeto de parâmetro evita trocar a ordem de dois Strings sem o compilador perceber.
     */
    public record SupplierData(String name, Cnpj cnpj, String contactName, String phone, Email email) {
    }
}
