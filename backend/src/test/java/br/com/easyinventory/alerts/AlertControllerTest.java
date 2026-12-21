package br.com.easyinventory.alerts;

import static br.com.easyinventory.JsonRequests.postEmpty;
import static br.com.easyinventory.JsonRequests.postJson;
import static br.com.easyinventory.JsonRequests.putJson;
import static br.com.easyinventory.MenuFixtures.line;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

import br.com.easyinventory.CatalogFixtures;
import br.com.easyinventory.IntegrationTest;
import br.com.easyinventory.MenuFixtures;
import br.com.easyinventory.TestData;
import br.com.easyinventory.shared.domain.MeasureUnit;
import br.com.easyinventory.shared.security.Role;
import br.com.easyinventory.users.User;
import jakarta.servlet.http.Cookie;

/**
 * /api/alerts/stock: alerta calculado na hora a partir dos saldos, no alcance de cada um.
 *
 * Cenário: na unidade Centro, farinha com 500 g e mínimo de 1 kg (abaixo do mínimo) e
 * mussarela com -200 g (um pedido consumiu sem saldo). Na unidade Norte, só a farinha
 * abaixo do mínimo. O gerente e o atendente trabalham só no Centro.
 */
@IntegrationTest
@Transactional
class AlertControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestData testData;

    @Autowired
    private CatalogFixtures catalog;

    @Autowired
    private MenuFixtures menu;

    private UUID centro;
    private UUID norte;
    private Cookie manager;
    private Cookie attendant;
    private Cookie admin;
    private UUID flour;
    private UUID cheese;

    @BeforeEach
    void setUp() throws Exception {
        centro = testData.unit("Centro").getId();
        norte = testData.unit("Norte").getId();
        manager = testData.sessionOf(testData.user("gerente@pizzaria.com", Role.MANAGER, centro));
        attendant = testData.sessionOf(testData.user("caixa@pizzaria.com", Role.ATTENDANT, centro));
        User owner = testData.admin("dono@pizzaria.com");
        admin = testData.sessionOf(owner);
        flour = catalog.ingredient("Farinha", MeasureUnit.G).getId();
        cheese = catalog.ingredient("Mussarela", MeasureUnit.G).getId();

        belowMinimum(centro);
        belowMinimum(norte);
        // pedido de uma pizza com 200 g de mussarela, sem mussarela no estoque: saldo -200 g
        UUID pizza = menu.variant("Margherita", 5000, line(cheese, "200"));
        String order = mockMvc.perform(postJson("/api/orders", """
                { "unitId": "%s", "items": [ { "variantId": "%s", "quantity": 1 } ] }
                """.formatted(centro, pizza)).cookie(attendant))
                .andReturn().getResponse().getContentAsString();
        mockMvc.perform(postEmpty("/api/orders/" + JsonPath.read(order, "$.id") + "/start").cookie(attendant))
                .andExpect(status().isOk());
    }

    @Test
    void gerenteVeOsAlertasDaSuaUnidadeComNegativoPrimeiro() throws Exception {
        mockMvc.perform(get("/api/alerts/stock").cookie(manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].kind").value("NEEDS_ADJUSTMENT"))
                .andExpect(jsonPath("$.content[0].ingredient.id").value(cheese.toString()))
                .andExpect(jsonPath("$.content[0].quantity").value(-200.0))
                .andExpect(jsonPath("$.content[0].unit.id").value(centro.toString()))
                .andExpect(jsonPath("$.content[1].kind").value("BELOW_MINIMUM"))
                .andExpect(jsonPath("$.content[1].quantity").value(500.0))
                .andExpect(jsonPath("$.content[1].minimumQuantity").value(1000.0));

        mockMvc.perform(get("/api/alerts/stock/summary").cookie(manager))
                .andExpect(jsonPath("$.belowMinimum").value(1))
                .andExpect(jsonPath("$.needsAdjustment").value(1))
                .andExpect(jsonPath("$.total").value(2));
    }

    @Test
    void atendenteTambemVeOsAlertas() throws Exception {
        mockMvc.perform(get("/api/alerts/stock/summary").cookie(attendant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2));
    }

    @Test
    void unidadeForaDoVinculoResponde404() throws Exception {
        mockMvc.perform(get("/api/alerts/stock").param("unitId", norte.toString()).cookie(manager))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminFiltraQualquerUnidade() throws Exception {
        mockMvc.perform(get("/api/alerts/stock").param("unitId", norte.toString()).cookie(admin))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].ingredient.id").value(flour.toString()));
    }

    @Test
    void alertaSomeQuandoOSaldoVoltaAoNormal() throws Exception {
        count(centro, flour, "1000");
        mockMvc.perform(get("/api/alerts/stock/summary").cookie(manager))
                .andExpect(jsonPath("$.belowMinimum").value(0))
                .andExpect(jsonPath("$.needsAdjustment").value(1));
    }

    @Test
    void ingredienteDesativadoSaiDoAlertaDeMinimoMasNaoDoNegativo() throws Exception {
        mockMvc.perform(postEmpty("/api/ingredients/" + flour + "/deactivate").cookie(admin))
                .andExpect(status().isOk());
        mockMvc.perform(postEmpty("/api/ingredients/" + cheese + "/deactivate").cookie(admin))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/alerts/stock").cookie(manager))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].kind").value("NEEDS_ADJUSTMENT"));
    }

    // ---------- apoio ----------

    /** 500 g com mínimo de 1 kg. */
    private void belowMinimum(UUID unit) throws Exception {
        mockMvc.perform(putJson("/api/units/" + unit + "/stock/" + flour + "/minimum", """
                { "minimum": { "amount": 1, "unit": "KG" } }
                """).cookie(admin)).andExpect(status().isOk());
        count(unit, flour, "500");
    }

    private void count(UUID unit, UUID ingredient, String grams) throws Exception {
        mockMvc.perform(postJson("/api/units/" + unit + "/movements/adjustments", """
                { "ingredientId": "%s", "countedQuantity": { "amount": %s, "unit": "G" }, "reason": "contagem" }
                """.formatted(ingredient, grams)).cookie(admin)).andExpect(status().isCreated());
    }
}
