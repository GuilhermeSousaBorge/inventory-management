package br.com.easyinventory.catalog;

import static br.com.easyinventory.catalog.CatalogTestSupport.postJson;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.IntegrationTest;
import br.com.easyinventory.TestData;
import jakarta.servlet.http.Cookie;

/** /api/suppliers: CNPJ e e-mail opcionais, validados e (o CNPJ) únicos. */
@IntegrationTest
@Transactional
class SupplierControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestData testData;

    private Cookie admin;

    @BeforeEach
    void setUp() {
        admin = testData.sessionOf(testData.admin("dono@pizzaria.com"));
    }

    @Test
    void criaComCnpjAlfanumericoEDevolveFormatado() throws Exception {
        mockMvc.perform(postJson("/api/suppliers", """
                        { "name": "Atacadão", "cnpj": "12abc34501de35", "contactName": "Rui",
                          "phone": "(11) 99999-0000", "email": "VENDAS@atacadao.com" }
                        """).cookie(admin))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cnpj").value("12.ABC.345/01DE-35"))
                .andExpect(jsonPath("$.email").value("vendas@atacadao.com"));
    }

    @Test
    void camposOpcionaisVaziosViramNull() throws Exception {
        mockMvc.perform(postJson("/api/suppliers", """
                        { "name": "Feira", "cnpj": "", "email": "  ", "phone": "" }
                        """).cookie(admin))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cnpj").doesNotExist())
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.phone").doesNotExist());
    }

    @Test
    void cnpjInvalidoDa400ERepetidoDa409() throws Exception {
        mockMvc.perform(postJson("/api/suppliers", "{ \"name\": \"A\", \"cnpj\": \"11.222.333/0001-82\" }")
                        .cookie(admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CNPJ"));

        mockMvc.perform(postJson("/api/suppliers", "{ \"name\": \"A\", \"cnpj\": \"11.222.333/0001-81\" }")
                .cookie(admin)).andExpect(status().isCreated());
        mockMvc.perform(postJson("/api/suppliers", "{ \"name\": \"B\", \"cnpj\": \"11222333000181\" }")
                        .cookie(admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SUPPLIER_CNPJ_TAKEN"));
    }

    @Test
    void buscaTambemPeloNomeDoContato() throws Exception {
        mockMvc.perform(postJson("/api/suppliers", "{ \"name\": \"Laticínios Sul\", \"contactName\": \"Marta\" }")
                .cookie(admin));

        mockMvc.perform(get("/api/suppliers?search=marta").cookie(admin))
                .andExpect(jsonPath("$.totalElements").value(1));
    }
}
