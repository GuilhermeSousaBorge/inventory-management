package br.com.easyinventory.units;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Corpo de POST /api/units e PUT /api/units/{id}. As anotações dão o erro por campo
 * (400 VALIDATION_ERROR) antes de chegar ao service; a entidade valida de novo,
 * porque ela não pode depender de quem a chamou.
 */
public record UnitRequest(
        @NotBlank @Size(max = Unit.NAME_MAX_LENGTH) String name,
        @Size(max = Unit.ADDRESS_MAX_LENGTH) String address) {
}
