package br.com.easyinventory.catalog;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corpo de POST /api/categories e PUT /api/categories/{id}. */
public record CategoryRequest(
        @NotBlank @Size(max = Category.NAME_MAX_LENGTH) String name,
        @Size(max = Category.DESCRIPTION_MAX_LENGTH) String description) {
}
