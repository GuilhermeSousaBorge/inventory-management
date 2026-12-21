package br.com.easyinventory.auth;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import br.com.easyinventory.TestData;

/** Requisições de login usadas pelos testes de autenticação. Os dados vêm do TestData. */
final class AuthTestSupport {

    static final String PASSWORD = TestData.PASSWORD;

    private AuthTestSupport() {
    }

    /** Login sem CSRF, para testar o fluxo de CSRF de verdade. */
    static MockHttpServletRequestBuilder rawLogin(String email, String password) {
        return post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "email": "%s", "password": "%s" }
                        """.formatted(email, password));
    }

    static MockHttpServletRequestBuilder login(String email, String password) {
        return rawLogin(email, password).with(csrf());
    }
}
