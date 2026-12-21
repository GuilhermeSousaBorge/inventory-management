package br.com.easyinventory.shared.api;

import java.util.ArrayList;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.media.Schema;

/**
 * O front gera os tipos TypeScript a partir do OpenAPI (npm run api:types).
 * Todo campo de um DTO de saída (*Response) sempre vem na resposta, então ele é
 * marcado como obrigatório; sem isso todos os campos chegariam opcionais no TypeScript.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenApiCustomizer responseFieldsAreRequired() {
        return openApi -> {
            if (openApi.getComponents() == null || openApi.getComponents().getSchemas() == null) {
                return;
            }
            openApi.getComponents().getSchemas().forEach((name, schema) -> markRequired(name, schema));
        };
    }

    private static void markRequired(String name, Schema<?> schema) {
        boolean isOutput = name.endsWith("Response") || name.startsWith("PageResponse");
        if (!isOutput || schema.getProperties() == null) {
            return;
        }
        schema.setRequired(new ArrayList<>(schema.getProperties().keySet()));
    }
}
