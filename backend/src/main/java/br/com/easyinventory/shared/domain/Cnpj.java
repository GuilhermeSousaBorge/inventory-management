package br.com.easyinventory.shared.domain;

import java.util.Locale;
import java.util.regex.Pattern;

import br.com.easyinventory.shared.error.InvalidDataException;

/**
 * CNPJ sempre válido, guardado sem pontuação e em maiúsculas (ex.: "12ABC34501DE35").
 *
 * Aceita o formato alfanumérico que a Receita Federal passou a emitir em julho de 2026:
 * as 12 primeiras posições podem ter letras e números, e os 2 dígitos verificadores
 * continuam numéricos. O CNPJ só de números é um caso particular do novo formato,
 * então o mesmo cálculo serve para os dois.
 *
 * Cálculo do dígito (módulo 11): cada caractere vale o código ASCII menos 48
 * ('0' = 0 ... '9' = 9, 'A' = 17 ... 'Z' = 42), é multiplicado por um peso e os
 * produtos são somados. Resto da divisão por 11 menor que 2 dá dígito 0; senão, 11 - resto.
 */
public record Cnpj(String value) {

    private static final Pattern FORMAT = Pattern.compile("^[A-Z0-9]{12}[0-9]{2}$");
    private static final int[] FIRST_WEIGHTS = {5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};
    private static final int[] SECOND_WEIGHTS = {6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};

    public Cnpj {
        if (value == null || value.isBlank()) {
            throw new InvalidDataException("CNPJ não pode ser vazio", "INVALID_CNPJ");
        }
        // aceita "12.ABC.345/01DE-35" e guarda "12ABC34501DE35"
        value = value.replaceAll("[.\\-/\\s]", "").toUpperCase(Locale.ROOT);
        if (!FORMAT.matcher(value).matches() || allSameCharacter(value) || !checkDigitsMatch(value)) {
            throw new InvalidDataException("CNPJ inválido", "INVALID_CNPJ");
        }
    }

    /** "12.ABC.345/01DE-35", o jeito de mostrar na tela. */
    public String formatted() {
        return "%s.%s.%s/%s-%s".formatted(value.substring(0, 2), value.substring(2, 5), value.substring(5, 8),
                value.substring(8, 12), value.substring(12));
    }

    private static boolean checkDigitsMatch(String value) {
        int first = checkDigit(value.substring(0, 12), FIRST_WEIGHTS);
        int second = checkDigit(value.substring(0, 12) + first, SECOND_WEIGHTS);
        return value.charAt(12) - '0' == first && value.charAt(13) - '0' == second;
    }

    private static int checkDigit(String base, int[] weights) {
        int sum = 0;
        for (int i = 0; i < weights.length; i++) {
            sum += (base.charAt(i) - '0') * weights[i];
        }
        int remainder = sum % 11;
        if (remainder < 2) {
            return 0;
        }
        return 11 - remainder;
    }

    /** "00000000000000" passa no cálculo, mas não é um CNPJ de verdade. */
    private static boolean allSameCharacter(String value) {
        return value.chars().distinct().count() == 1;
    }
}
