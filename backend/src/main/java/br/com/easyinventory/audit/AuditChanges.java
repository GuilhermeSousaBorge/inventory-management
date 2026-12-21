package br.com.easyinventory.audit;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/**
 * Compara dois estados de um registro e monta o JSON só com o que mudou:
 *
 *   {"price": {"before": 4500, "after": 5000}}
 *
 * Os estados chegam como JSON (o DTO de resposta convertido pelo Jackson), então a
 * comparação é genérica: serve para unidade, ingrediente, usuário ou qualquer DTO novo,
 * sem uma linha de código por tipo. Campos aninhados (a lista de variações de um
 * produto) são comparados inteiros: se algo dentro mudou, o campo todo aparece.
 *
 * Classe sem estado e sem Spring: só uma função, fácil de testar sozinha.
 */
final class AuditChanges {

    /** O id não muda e já fica na coluna entity_id; repeti-lo no JSON só faria barulho. */
    private static final Set<String> IGNORED = Set.of("id");

    private static final JsonNodeFactory NODES = JsonNodeFactory.instance;

    private AuditChanges() {
    }

    /**
     * @param before estado antes; null numa criação (todo campo preenchido aparece como novo)
     * @param after  estado depois; null numa ação sem detalhes
     */
    static ObjectNode between(JsonNode before, JsonNode after) {
        ObjectNode changes = NODES.objectNode();
        for (String field : fieldsOf(before, after)) {
            JsonNode old = valueOf(before, field);
            JsonNode current = valueOf(after, field);
            if (Objects.equals(old, current)) {
                continue;
            }
            ObjectNode change = changes.putObject(field);
            change.set("before", old);
            change.set("after", current);
        }
        return changes;
    }

    /** Campos dos dois lados, na ordem em que aparecem no DTO (a tela mostra nessa ordem). */
    private static Set<String> fieldsOf(JsonNode before, JsonNode after) {
        Set<String> fields = new LinkedHashSet<>();
        addFields(fields, after);
        addFields(fields, before);
        fields.removeAll(IGNORED);
        return fields;
    }

    private static void addFields(Set<String> fields, JsonNode node) {
        if (node == null) {
            return;
        }
        for (Map.Entry<String, JsonNode> property : node.properties()) {
            fields.add(property.getKey());
        }
    }

    /** Campo ausente ou estado inexistente viram null em JSON, para comparar e gravar igual. */
    private static JsonNode valueOf(JsonNode node, String field) {
        if (node == null || node.get(field) == null) {
            return NODES.nullNode();
        }
        return node.get(field);
    }
}
