package br.com.easyinventory.shared.domain;

import br.com.easyinventory.shared.error.InvalidDataException;

/**
 * Regras de texto que todas as entidades repetiam: tirar espaços das pontas, recusar
 * vazio quando é obrigatório, transformar vazio em null quando é opcional e limitar o
 * tamanho ao da coluna. As entidades chamam isto nos métodos de fábrica e de edição.
 */
public final class Texts {

    private Texts() {
    }

    /** Texto obrigatório: devolve sem espaços nas pontas ou lança InvalidDataException. */
    public static String required(String value, int maxLength, String fieldLabel, String code) {
        if (value == null || value.isBlank()) {
            throw new InvalidDataException(fieldLabel + " não pode ser vazio", code);
        }
        return limited(value.trim(), maxLength, fieldLabel, code);
    }

    /** Texto opcional: "" e "   " viram null, para o banco não guardar dois jeitos de "não tem". */
    public static String optional(String value, int maxLength, String fieldLabel, String code) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return limited(value.trim(), maxLength, fieldLabel, code);
    }

    private static String limited(String value, int maxLength, String fieldLabel, String code) {
        if (value.length() > maxLength) {
            throw new InvalidDataException(
                    "%s não pode ter mais de %d caracteres".formatted(fieldLabel, maxLength), code);
        }
        return value;
    }
}
