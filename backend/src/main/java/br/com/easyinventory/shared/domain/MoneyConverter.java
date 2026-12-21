package br.com.easyinventory.shared.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Grava Money como BIGINT (centavos); autoApply vale para todo campo do tipo Money. */
@Converter(autoApply = true)
public class MoneyConverter implements AttributeConverter<Money, Long> {

    @Override
    public Long convertToDatabaseColumn(Money attribute) {
        if (attribute == null) {
            return null;
        }
        return attribute.cents();
    }

    @Override
    public Money convertToEntityAttribute(Long dbData) {
        if (dbData == null) {
            return null;
        }
        return new Money(dbData);
    }
}
