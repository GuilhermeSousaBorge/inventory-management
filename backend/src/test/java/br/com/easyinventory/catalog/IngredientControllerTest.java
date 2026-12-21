package br.com.easyinventory.catalog;

import static br.com.easyinventory.catalog.CatalogTestSupport.postEmpty;
import static br.com.easyinventory.catalog.CatalogTestSupport.postJson;
import static br.com.easyinventory.catalog.CatalogTestSupport.putJson;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

import br.com.easyinventory.IntegrationTest;
import br.com.easyinventory.TestData;
import br.com.easyinventory.shared.security.Role;
import jakarta.servlet.http.Cookie;

/** /api/ingredients: categoria obrigatória e ativa, fornecedor padrão opcional, medida fixa na grandeza. */
@IntegrationTest
@Transactional
class IngredientControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestData testData;

    private Cookie manager;
    private String dairy;
    private String supplier;

    @BeforeEach
    void setUp() throws Exception {
        manager = testData.sessionOf(testData.user("gerente@pizzaria.com", Role.MANAGER));
        dairy = idOf(postJson("/api/categories", "{ \"name\": \"Laticínios\" }"));
        supplier = idOf(postJson("/api/suppliers", "{ \"name\": \"Laticínios Sul\" }"));
    }

    @Test
    void criaComCategoriaEFornecedorResumidos() throws Exception {
        mockMvc.perform(postJson("/api/ingredients", ingredient("Mussarela", dairy, "KG", supplier)).cookie(manager))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.category.name").value("Laticínios"))
                .andExpect(jsonPath("$.defaultSupplier.name").value("Laticínios Sul"))
                .andExpect(jsonPath("$.measureUnit").value("KG"));
    }

    @Test
    void categoriaInexistenteOuDesativadaDa400() throws Exception {
        mockMvc.perform(postJson("/api/ingredients", ingredient("Mussarela", UUID.randomUUID().toString(), "KG", null))
                        .cookie(manager))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CATEGORY"));

        mockMvc.perform(postEmpty("/api/categories/" + dairy + "/deactivate").cookie(manager));
        mockMvc.perform(postJson("/api/ingredients", ingredient("Mussarela", dairy, "KG", null)).cookie(manager))
                .andExpect(jsonPath("$.code").value("INVALID_CATEGORY"));
    }

    @Test
    void medidaInvalidaDa400() throws Exception {
        mockMvc.perform(postJson("/api/ingredients", ingredient("Mussarela", dairy, "CX", null)).cookie(manager))
                .andExpect(status().isBadRequest());
    }

    @Test
    void trocaDeMedidaSoDentroDaMesmaGrandeza() throws Exception {
        String id = idOf(postJson("/api/ingredients", ingredient("Mussarela", dairy, "KG", null)));

        mockMvc.perform(putJson("/api/ingredients/" + id, ingredient("Mussarela", dairy, "G", null)).cookie(manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.measureUnit").value("G"));
        mockMvc.perform(putJson("/api/ingredients/" + id, ingredient("Mussarela", dairy, "L", null)).cookie(manager))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INCOMPATIBLE_UNITS"));
    }

    @Test
    void editarMantendoCategoriaDesativadaEPermitido() throws Exception {
        String id = idOf(postJson("/api/ingredients", ingredient("Mussarela", dairy, "KG", supplier)));
        mockMvc.perform(postEmpty("/api/categories/" + dairy + "/deactivate").cookie(manager));
        mockMvc.perform(postEmpty("/api/suppliers/" + supplier + "/deactivate").cookie(manager));

        mockMvc.perform(putJson("/api/ingredients/" + id, ingredient("Mussarela fatiada", dairy, "KG", supplier))
                        .cookie(manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Mussarela fatiada"));
    }

    @Test
    void nomeRepetidoDa409EFiltraPorCategoria() throws Exception {
        idOf(postJson("/api/ingredients", ingredient("Mussarela", dairy, "KG", null)));
        String boxes = idOf(postJson("/api/categories", "{ \"name\": \"Embalagens\" }"));
        idOf(postJson("/api/ingredients", ingredient("Caixa de pizza", boxes, "UN", null)));

        mockMvc.perform(postJson("/api/ingredients", ingredient("MUSSARELA", dairy, "KG", null)).cookie(manager))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INGREDIENT_NAME_TAKEN"));
        mockMvc.perform(get("/api/ingredients?categoryId=" + boxes).cookie(manager))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Caixa de pizza"));
    }

    @Test
    void tabelaDeConversaoPublicada() throws Exception {
        mockMvc.perform(get("/api/measure-units").cookie(manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0].code").value("KG"))
                .andExpect(jsonPath("$[0].base").value("G"))
                .andExpect(jsonPath("$[0].factorToBase").value(1000));
    }

    private String idOf(MockHttpServletRequestBuilder request)
            throws Exception {
        String body = mockMvc.perform(request.cookie(manager))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private static String ingredient(String name, String categoryId, String unit, String supplierId) {
        String supplierJson = supplierId == null ? "null" : "\"" + supplierId + "\"";
        return """
                { "name": "%s", "categoryId": "%s", "measureUnit": "%s", "defaultSupplierId": %s }
                """.formatted(name, categoryId, unit, supplierJson);
    }
}
