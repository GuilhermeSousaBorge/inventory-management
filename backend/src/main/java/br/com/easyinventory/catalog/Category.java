package br.com.easyinventory.catalog;

import java.time.ZonedDateTime;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import br.com.easyinventory.shared.domain.Texts;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Agrupamento de ingredientes (laticínios, embalagens). Vale para a pizzaria inteira. */
@Entity
@Table(name = "categories")
public class Category {

    static final int NAME_MAX_LENGTH = 80;
    static final int DESCRIPTION_MAX_LENGTH = 255;

    @Id
    private UUID id;

    @Column(nullable = false, length = NAME_MAX_LENGTH)
    private String name;

    @Column(length = DESCRIPTION_MAX_LENGTH)
    private String description;

    @Column(nullable = false)
    private boolean active;

    @CreationTimestamp
    private ZonedDateTime createdAt;

    @UpdateTimestamp
    private ZonedDateTime updatedAt;

    protected Category() {
        // exigido pelo JPA
    }

    private Category(String name, String description) {
        this.id = UUID.randomUUID();
        this.active = true;
        update(name, description);
    }

    public static Category create(String name, String description) {
        return new Category(name, description);
    }

    public void update(String name, String description) {
        this.name = Texts.required(name, NAME_MAX_LENGTH, "O nome", "INVALID_CATEGORY_NAME");
        this.description = Texts.optional(description, DESCRIPTION_MAX_LENGTH, "A descrição",
                "INVALID_CATEGORY_DESCRIPTION");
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

    public String getDescription() {
        return description;
    }

    public boolean isActive() {
        return active;
    }
}
