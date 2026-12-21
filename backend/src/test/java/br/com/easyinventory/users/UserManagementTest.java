package br.com.easyinventory.users;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.IntegrationTest;
import br.com.easyinventory.TestData;
import br.com.easyinventory.shared.security.Role;
import br.com.easyinventory.units.Unit;
import jakarta.servlet.http.Cookie;

/** Gestão de usuários pelo admin (/api/users) e regras de vínculo com unidades. */
@IntegrationTest
@Transactional
class UserManagementTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestData testData;

    private User adminUser;
    private Cookie admin;
    private Unit centro;

    @BeforeEach
    void setUp() {
        adminUser = testData.admin("dono@pizzaria.com");
        admin = testData.sessionOf(adminUser);
        centro = testData.unit("Centro");
    }

    @Test
    void adminCriaGerenteQueConsegueEntrar() throws Exception {
        mockMvc.perform(createUser("bia@pizzaria.com", "MANAGER", centro.getId()).cookie(admin))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("bia@pizzaria.com"))
                .andExpect(jsonPath("$.role").value("MANAGER"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.units[0].name").value(centro.getName()))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        mockMvc.perform(login("bia@pizzaria.com", "senha-inicial-1")).andExpect(status().isOk());
    }

    @Test
    void gerenteSemUnidadeDa400() throws Exception {
        mockMvc.perform(createUser("bia@pizzaria.com", "MANAGER").cookie(admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("USER_UNITS_REQUIRED"));
    }

    @Test
    void unidadeInexistenteOuDesativadaNoVinculoDa400() throws Exception {
        Unit closed = testData.unit("Fechada");
        closed.deactivate();

        mockMvc.perform(createUser("bia@pizzaria.com", "ATTENDANT", closed.getId()).cookie(admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_UNIT"));
        mockMvc.perform(createUser("bia@pizzaria.com", "ATTENDANT", UUID.randomUUID()).cookie(admin))
                .andExpect(jsonPath("$.code").value("INVALID_UNIT"));
    }

    @Test
    void emailRepetidoDa409() throws Exception {
        mockMvc.perform(createUser("DONO@pizzaria.com", "ADMIN").cookie(admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USER_EMAIL_TAKEN"));
    }

    @Test
    void senhaCurtaDa400() throws Exception {
        mockMvc.perform(post("/api/users").with(csrf()).cookie(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Bia", "email": "bia@pizzaria.com", "role": "ADMIN", "password": "curta" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("password"));
    }

    @Test
    void gerenteEAtendenteNaoGerenciamUsuarios() throws Exception {
        Cookie manager = testData.sessionOf(testData.user("gerente@pizzaria.com", Role.MANAGER));
        Cookie attendant = testData.sessionOf(testData.user("caixa@pizzaria.com", Role.ATTENDANT));

        mockMvc.perform(get("/api/users").cookie(manager)).andExpect(status().isForbidden());
        mockMvc.perform(createUser("x@pizzaria.com", "ADMIN").cookie(attendant)).andExpect(status().isForbidden());
    }

    @Test
    void listaBuscaPorNomeOuEmailEFiltraPorSituacao() throws Exception {
        User bia = testData.user("bia@pizzaria.com", Role.ATTENDANT, centro.getId());
        bia.deactivate();

        mockMvc.perform(get("/api/users?search=BIA@").cookie(admin))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].units[0].id").value(centro.getId().toString()));
        mockMvc.perform(get("/api/users?active=false").cookie(admin))
                .andExpect(jsonPath("$.content[*].email").value(hasItem("bia@pizzaria.com")))
                .andExpect(jsonPath("$.content[*].active").value(everyItem(is(false))));
    }

    @Test
    void editarTrocaUnidadesEMantemUnidadeAntigaDesativada() throws Exception {
        Unit old = testData.unit("Antiga");
        User bia = testData.user("bia@pizzaria.com", Role.ATTENDANT, old.getId());
        old.deactivate();

        // manter a unidade antiga (já desativada) e acrescentar uma ativa é permitido
        mockMvc.perform(updateUser(bia.getId(), "bia@pizzaria.com", "ATTENDANT", old.getId(), centro.getId())
                        .cookie(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.units.length()").value(2));
    }

    @Test
    void adminNaoDesativaASiMesmoNemMudaOProprioPerfil() throws Exception {
        mockMvc.perform(post("/api/users/" + adminUser.getId() + "/deactivate").with(csrf()).cookie(admin))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CANNOT_CHANGE_OWN_ACCESS"));
        mockMvc.perform(updateUser(adminUser.getId(), "dono@pizzaria.com", "MANAGER", centro.getId()).cookie(admin))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void usuarioInexistenteDa404() throws Exception {
        mockMvc.perform(get("/api/users/" + UUID.randomUUID()).cookie(admin))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
    }

    private MockHttpServletRequestBuilder createUser(String email, String role, UUID... unitIds) {
        return post("/api/users").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "name": "Bia Lima", "email": "%s", "role": "%s", "password": "senha-inicial-1",
                          "unitIds": %s }
                        """.formatted(email, role, json(unitIds)));
    }

    private MockHttpServletRequestBuilder updateUser(UUID id, String email, String role, UUID... unitIds) {
        return put("/api/users/" + id).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "name": "Bia Lima", "email": "%s", "role": "%s", "unitIds": %s }
                        """.formatted(email, role, json(unitIds)));
    }

    static MockHttpServletRequestBuilder login(String email, String password) {
        return post("/api/auth/login").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "email": "%s", "password": "%s" }
                        """.formatted(email, password));
    }

    private static String json(UUID... ids) {
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < ids.length; i++) {
            out.append(i == 0 ? "" : ",").append('"').append(ids[i]).append('"');
        }
        return out.append(']').toString();
    }
}
