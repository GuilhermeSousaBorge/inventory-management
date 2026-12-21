package br.com.easyinventory.catalog;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Requisições JSON com CSRF, usadas pelos testes do catálogo. */
final class CatalogTestSupport {

    private CatalogTestSupport() {
    }

    static MockHttpServletRequestBuilder postJson(String path, String json) {
        return post(path).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json);
    }

    static MockHttpServletRequestBuilder putJson(String path, String json) {
        return put(path).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json);
    }

    static MockHttpServletRequestBuilder postEmpty(String path) {
        return post(path).with(csrf());
    }
}
