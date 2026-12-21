package br.com.easyinventory.shared.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Grava o Cnpj como texto; autoApply vale para todo campo do tipo Cnpj (igual ao EmailConverter). */
@Converter(autoApply = true)
public class CnpjConverter implements AttributeConverter<Cnpj, String> {

    @Override
    public String convertToDatabaseColumn(Cnpj attribute) {
        if (attribute == null) {
            return null;
        }
        return attribute.value();
    }

    @Override
    public Cnpj convertToEntityAttribute(String dbData) {
        if (dbData == null) {
            return null;
        }
        return new Cnpj(dbData);
    }
}
