package br.com.easyinventory.shared.domain;

import java.util.Locale;
import java.util.regex.Pattern;

import br.com.easyinventory.shared.error.InvalidDataException;

/**
 * E-mail sempre válido e normalizado (minúsculo, sem espaços).
 * Object Calisthenics: primitivo com significado vira tipo, e a validação mora num lugar só.
 */
public record Email(String value) {

    private static final int MAX_LENGTH = 254;
    private static final Pattern PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    public Email {
        if (value == null || value.isBlank()) {
            throw new InvalidDataException("E-mail não pode ser vazio", "INVALID_EMAIL");
        }
        value = value.trim().toLowerCase(Locale.ROOT);
        if (value.length() > MAX_LENGTH || !PATTERN.matcher(value).matches()) {
            throw new InvalidDataException("E-mail inválido", "INVALID_EMAIL");
        }
    }
}
