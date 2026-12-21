package br.com.easyinventory.catalog;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** Como uma categoria sai na API. */
public record CategoryResponse(UUID id, String name, @Schema(nullable = true) String description, boolean active) {

    static CategoryResponse from(Category category) {
        return new CategoryResponse(category.getId(), category.getName(), category.getDescription(),
                category.isActive());
    }
}
