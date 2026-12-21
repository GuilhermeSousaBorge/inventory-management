package br.com.easyinventory.stock;

import static br.com.easyinventory.JsonRequests.postJson;
import static br.com.easyinventory.JsonRequests.putJson;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.CatalogFixtures;
import br.com.easyinventory.IntegrationTest;
import br.com.easyinventory.TestData;
import br.com.easyinventory.shared.domain.MeasureUnit;
import br.com.easyinventory.shared.security.Role;
import jakarta.servlet.http.Cookie;

/** /api/units/{unitId}/stock: saldo por unidade, estoque mínimo e o escopo por unidade. */
@IntegrationTest
@Transactional
class StockControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestData testData;

    @Autowired
    private CatalogFixtures catalog;

    private UUID unit;
    private Cookie manager;
    private UUID flour;
    private String flourName;

    @BeforeEach
    void setUp() {
        unit = testData.unit("Centro").getId();
        manager = testData.sessionOf(testData.user("gerente@pizzaria.com", Role.MANAGER, unit));
        var ingredient = catalog.ingredient("Farinha", MeasureUnit.KG);
        flour = ingredient.getId();
        flourName = ingredient.getName();
    }

    @Test
    void ingredienteSemMovimentoApareceComSaldoZero() throws Exception {
        mockMvc.perform(get(stock()).param("search", flourName).cookie(manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].quantity").value(0))
                .andExpect(jsonPath("$.content[0].measureUnit").value("KG"))
                .andExpect(jsonPath("$.content[0].minimumQuantity").doesNotExist())
                .andExpect(jsonPath("$.content[0].belowMinimum").value(false));
    }

    @Test
    void minimoEmOutraMedidaDaMesmaGrandezaEFiltroAbaixoDoMinimo() throws Exception {
        // 5000 g de mínimo para um ingrediente em kg: sai como 5 kg
        mockMvc.perform(putJson(stock() + "/" + flour + "/minimum", """
                        { "minimum": { "amount": 5000, "unit": "G" } }
                        """).cookie(manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minimumQuantity").value(5))
                .andExpect(jsonPath("$.belowMinimum").value(true));

        mockMvc.perform(get(stock() + "?belowMinimum=true&size=100").cookie(manager))
                .andExpect(jsonPath("$.content[?(@.ingredient.id == '" + flour + "')]").exists());

        mockMvc.perform(postJson(movements() + "/adjustments", """
                        { "ingredientId": "%s", "countedQuantity": { "amount": 5, "unit": "KG" }, "reason": "contagem" }
                        """.formatted(flour)).cookie(manager))
                .andExpect(status().isCreated());
        // com saldo igual ao mínimo ainda não está abaixo
        mockMvc.perform(get(stock() + "?belowMinimum=true&size=100").cookie(manager))
                .andExpect(jsonPath("$.content[?(@.ingredient.id == '" + flour + "')]").doesNotExist());
    }

    @Test
    void minimoNuloTiraOMinimoEOutraGrandezaDa400() throws Exception {
        mockMvc.perform(putJson(stock() + "/" + flour + "/minimum", """
                        { "minimum": { "amount": 2, "unit": "L" } }
                        """).cookie(manager))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INCOMPATIBLE_UNITS"));
        mockMvc.perform(putJson(stock() + "/" + flour + "/minimum", "{ \"minimum\": null }").cookie(manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minimumQuantity").doesNotExist());
    }

    @Test
    void atendenteConsultaMasNaoDefineMinimo() throws Exception {
        Cookie attendant = testData.sessionOf(testData.user("caixa@pizzaria.com", Role.ATTENDANT, unit));

        mockMvc.perform(get(stock()).cookie(attendant)).andExpect(status().isOk());
        mockMvc.perform(putJson(stock() + "/" + flour + "/minimum", "{ \"minimum\": null }").cookie(attendant))
                .andExpect(status().isForbidden());
    }

    @Test
    void unidadeForaDoVinculoResponde404() throws Exception {
        UUID other = testData.unit("Bairro").getId();

        mockMvc.perform(get("/api/units/" + other + "/stock").cookie(manager))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("UNIT_NOT_FOUND"));
        mockMvc.perform(putJson("/api/units/" + other + "/stock/" + flour + "/minimum", "{ \"minimum\": null }")
                        .cookie(manager))
                .andExpect(status().isNotFound());
    }

    private String stock() {
        return "/api/units/" + unit + "/stock";
    }

    private String movements() {
        return "/api/units/" + unit + "/movements";
    }
}
