package br.com.easyinventory.menu;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Uma variação no corpo do produto. O nome identifica a variação dentro do produto
 * (veja Product.replaceVariants), por isso não há id aqui.
 *
 * @param priceCents preço em centavos (R$ 54,90 = 5490), o mesmo em todas as unidades.
 *                   O teto de R$ 100 mil barra erro de digitação.
 */
public record VariantRequest(
        @NotBlank @Size(max = ProductVariant.NAME_MAX_LENGTH) String name,
        @NotNull @PositiveOrZero @Max(10_000_000L) Long priceCents,
        @NotEmpty @Size(max = 50) List<@Valid @NotNull RecipeItemRequest> recipe) {
}
