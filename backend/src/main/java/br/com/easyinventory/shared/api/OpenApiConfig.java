package br.com.easyinventory.shared.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.media.Schema;

/**
 * O front gera os tipos TypeScript a partir do OpenAPI (npm run api:types). Este
 * ajuste roda depois que o springdoc monta o documento e corrige dois pontos:
 *
 * 1. Todo campo de um DTO de saída sempre vem na resposta, então ele é marcado como
 *    obrigatório; sem isso todos os campos chegariam opcionais no TypeScript. DTO de saída
 *    é, por convenção de nome: *Response, PageResponse*, e as referências curtas que vão
 *    dentro deles (*Summary, *Ref).
 *
 * 2. "Obrigatório" quer dizer "a chave sempre vem", não "nunca é null". Campos que podem
 *    vir null levam @Schema(nullable = true) no record e saem como "tipo ou null"
 *    (no TypeScript, `string | null`), o que obriga a tela a tratar a ausência. Para um
 *    campo que é outro objeto ($ref), o springdoc gera um formato que as ferramentas não
 *    entendem; ele é reescrito como "anyOf: [objeto, null]", o jeito do OpenAPI 3.1.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenApiCustomizer responseFields() {
        return openApi -> {
            if (openApi.getComponents() == null || openApi.getComponents().getSchemas() == null) {
                return;
            }
            openApi.getComponents().getSchemas().forEach(OpenApiConfig::adjust);
        };
    }

    private static void adjust(String name, Schema<?> schema) {
        if (schema.getProperties() == null) {
            return;
        }
        fixNullableRefs(schema.getProperties());
        boolean isOutput = name.endsWith("Response") || name.startsWith("PageResponse")
                || name.endsWith("Summary") || name.endsWith("Ref");
        if (!isOutput) {
            return;
        }
        schema.setRequired(new ArrayList<>(schema.getProperties().keySet()));
    }

    @SuppressWarnings("rawtypes")
    private static void fixNullableRefs(Map<String, Schema> properties) {
        properties.replaceAll((field, property) -> {
            boolean nullableRef = property.get$ref() != null && property.getTypes() != null
                    && property.getTypes().contains("null");
            if (!nullableRef) {
                return property;
            }
            return new Schema<>().anyOf(List.of(new Schema<>().$ref(property.get$ref()),
                    new Schema<>().typesItem("null")));
        });
    }
}
