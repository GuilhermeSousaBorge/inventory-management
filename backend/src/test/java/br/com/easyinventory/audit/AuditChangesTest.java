package br.com.easyinventory.audit;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/** Regra do AuditChanges: só o que mudou, com antes e depois; o id nunca entra. */
class AuditChangesTest {

    private final ObjectMapper mapper = JsonMapper.builder().build();

    @Test
    void edicaoGuardaSoOsCamposQueMudaram() {
        JsonNode changes = AuditChanges.between(json("""
                {"id": "1", "name": "Farinha", "active": true, "price": 4500}
                """), json("""
                {"id": "1", "name": "Farinha 00", "active": true, "price": 5000}
                """));

        assertThat(changes.propertyNames()).containsExactly("name", "price");
        assertThat(changes.get("price").get("before").asInt()).isEqualTo(4500);
        assertThat(changes.get("price").get("after").asInt()).isEqualTo(5000);
    }

    @Test
    void criacaoMostraCadaCampoComoNovo() {
        JsonNode changes = AuditChanges.between(null, json("""
                {"id": "1", "name": "Farinha", "description": null}
                """));

        assertThat(changes.propertyNames()).containsExactly("name");
        assertThat(changes.get("name").get("before").isNull()).isTrue();
    }

    @Test
    void semEstadosNaoHaMudancas() {
        assertThat(AuditChanges.between(null, null).isEmpty()).isTrue();
    }

    @Test
    void listaQueMudouApareceInteira() {
        JsonNode changes = AuditChanges.between(json("""
                {"variants": [{"name": "P", "price": 3000}]}
                """), json("""
                {"variants": [{"name": "P", "price": 3500}]}
                """));

        assertThat(changes.get("variants").get("after").get(0).get("price").asInt()).isEqualTo(3500);
    }

    private JsonNode json(String text) {
        return mapper.readTree(text);
    }
}
