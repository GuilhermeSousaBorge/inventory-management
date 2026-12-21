package br.com.easyinventory.shared.api;

import java.util.Locale;

/**
 * Transforma o texto digitado na busca em padrão do LIKE: "Mussa" vira "%mussa%".
 *
 * % e _ são curingas no LIKE; sem escapar, buscar "_" acharia tudo. O Postgres usa a
 * barra invertida como escape padrão, então "\_" passa a significar o caractere "_".
 */
public final class SearchPattern {

    private SearchPattern() {
    }

    public static String contains(String search) {
        if (search == null || search.isBlank()) {
            return "%";
        }
        String escaped = search.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
