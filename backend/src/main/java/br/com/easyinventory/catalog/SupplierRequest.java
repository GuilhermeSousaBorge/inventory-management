package br.com.easyinventory.catalog;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Corpo de POST /api/suppliers e PUT /api/suppliers/{id}. CNPJ aceita com ou sem
 * pontuação; e-mail e CNPJ vazios são tratados como "não informado".
 */
public record SupplierRequest(
        @NotBlank @Size(max = Supplier.NAME_MAX_LENGTH) String name,
        String cnpj,
        @Size(max = Supplier.CONTACT_MAX_LENGTH) String contactName,
        @Size(max = Supplier.PHONE_MAX_LENGTH) String phone,
        String email) {
}
