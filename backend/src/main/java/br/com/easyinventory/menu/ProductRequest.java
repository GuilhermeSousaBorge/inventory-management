package br.com.easyinventory.menu;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Corpo de POST /api/products e PUT /api/products/{id}: o produto inteiro, com as
 * variações e as fichas. Variação ativa que não vier na lista sai do cardápio.
 */
public record ProductRequest(
        @NotBlank @Size(max = Product.NAME_MAX_LENGTH) String name,
        @Size(max = Product.DESCRIPTION_MAX_LENGTH) String description,
        @NotEmpty @Size(max = 20) List<@Valid @NotNull VariantRequest> variants) {
}
