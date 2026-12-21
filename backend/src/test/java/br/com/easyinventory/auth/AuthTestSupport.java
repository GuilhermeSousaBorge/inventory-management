package br.com.easyinventory.auth;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import br.com.easyinventory.shared.domain.Email;

/** Dados e requisições usados pelos testes de autenticação. */
final class AuthTestSupport {

    static final String PASSWORD = "senha-forte-123";

    private AuthTestSupport() {
    }

    static User activeUser(UserRepository users, PasswordEncoder encoder, String email, Role role) {
        return users.save(User.create("Ana Souza", new Email(email), role, encoder.encode(PASSWORD)));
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
