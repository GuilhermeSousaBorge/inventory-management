package br.com.easyinventory.catalog;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

import br.com.easyinventory.shared.domain.Cnpj;
import br.com.easyinventory.shared.domain.Email;

/**
 * Como um fornecedor sai na API. O CNPJ sai formatado ("12.ABC.345/01DE-35").
 * Campos opcionais não informados saem como null.
 */
public record SupplierResponse(UUID id, String name, @Schema(nullable = true) String cnpj, @Schema(nullable = true) String contactName,
        @Schema(nullable = true) String phone, @Schema(nullable = true) String email, boolean active) {

    static SupplierResponse from(Supplier supplier) {
        return new SupplierResponse(supplier.getId(), supplier.getName(), formatted(supplier.getCnpj()),
                supplier.getContactName(), supplier.getPhone(), value(supplier.getEmail()), supplier.isActive());
    }

    private static String formatted(Cnpj cnpj) {
        if (cnpj == null) {
            return null;
        }
        return cnpj.formatted();
    }

    private static String value(Email email) {
        if (email == null) {
            return null;
        }
        return email.value();
    }
}
