package br.com.easyinventory.notifications;

import static br.com.easyinventory.JsonRequests.postJson;
import static br.com.easyinventory.JsonRequests.putJson;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.CatalogFixtures;
import br.com.easyinventory.IntegrationTest;
import br.com.easyinventory.RecordingChannel;
import br.com.easyinventory.TestData;
import br.com.easyinventory.shared.domain.MeasureUnit;
import br.com.easyinventory.shared.security.Role;
import br.com.easyinventory.users.User;
import jakarta.servlet.http.Cookie;

/** Resumo diário do estoque: quem recebe, o que recebe e a garantia de um por dia. */
@IntegrationTest
@Transactional
class StockSummaryServiceTest {

    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestData testData;

    @Autowired
    private CatalogFixtures catalog;

    @Autowired
    private RecordingChannel channel;

    @Autowired
    private StockSummaryService stockSummaryService;

    @Autowired
    private StockSummaryDeliveryRepository deliveryRepository;

    private UUID unit;
    private User managerUser;
    private Cookie manager;
    private Cookie admin;

    @BeforeEach
    void setUp() {
        channel.reset();
        unit = testData.unit("Centro").getId();
        managerUser = testData.user("gerente@pizzaria.com", Role.MANAGER, unit);
        manager = testData.sessionOf(managerUser);
        admin = testData.sessionOf(testData.admin("dono@pizzaria.com"));
    }

    @Test
    void cadaUmRecebeSoAsSuasUnidadesEOAtendenteNaoRecebe() throws Exception {
        UUID north = testData.unit("Norte").getId();
        testData.user("caixa@pizzaria.com", Role.ATTENDANT, unit);
        belowMinimum(unit);
        belowMinimum(north);

        stockSummaryService.sendToday();

        assertThat(channel.sentTo("gerente@pizzaria.com")).singleElement().satisfies(summary -> {
            assertThat(summary.date()).isEqualTo(TODAY);
            assertThat(summary.total()).isEqualTo(1);
            assertThat(summary.alerts()).singleElement()
                    .satisfies(alert -> assertThat(alert.unit().id()).isEqualTo(unit));
        });
        assertThat(channel.sentTo("dono@pizzaria.com").getFirst().alerts())
                .extracting(alert -> alert.unit().id()).contains(unit, north);
        assertThat(channel.sentTo("caixa@pizzaria.com")).isEmpty();
    }

    @Test
    void rodarDeNovoNoMesmoDiaNaoRepete() throws Exception {
        belowMinimum(unit);
        stockSummaryService.sendToday();
        stockSummaryService.sendToday();
        assertThat(channel.sentTo("gerente@pizzaria.com")).hasSize(1);
        assertThat(delivery().getStatus()).isEqualTo(DeliveryStatus.SENT);
    }

    @Test
    void semAlertaNaoEnviaNemSeOItemCairMaisTarde() throws Exception {
        stockSummaryService.sendToday();
        assertThat(delivery().getStatus()).isEqualTo(DeliveryStatus.EMPTY);

        belowMinimum(unit);
        stockSummaryService.sendToday();
        assertThat(channel.sentTo("gerente@pizzaria.com")).isEmpty();
    }

    @Test
    void falhaDeUmNaoImpedeOsOutrosEETentadaDeNovo() throws Exception {
        belowMinimum(unit);
        channel.failFor("gerente@pizzaria.com");
        stockSummaryService.sendToday();
        assertThat(channel.sentTo("dono@pizzaria.com")).hasSize(1);
        assertThat(delivery().getStatus()).isEqualTo(DeliveryStatus.FAILED);

        channel.failFor("");
        stockSummaryService.sendToday();
        assertThat(channel.sentTo("gerente@pizzaria.com")).hasSize(1);
        assertThat(channel.sentTo("dono@pizzaria.com")).hasSize(1);
        assertThat(delivery().getStatus()).isEqualTo(DeliveryStatus.SENT);
        assertThat(delivery().getAttempts()).isEqualTo(2);
    }

    @Test
    void quemDesligouEmMinhaContaNaoRecebe() throws Exception {
        belowMinimum(unit);
        mockMvc.perform(get("/api/me").cookie(manager)).andExpect(jsonPath("$.stockSummaryEnabled").value(true));
        mockMvc.perform(putJson("/api/me/notifications", """
                { "stockSummaryEnabled": false }
                """).cookie(manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stockSummaryEnabled").value(false));

        stockSummaryService.sendToday();
        assertThat(channel.sentTo("gerente@pizzaria.com")).isEmpty();
        assertThat(channel.sentTo("dono@pizzaria.com")).hasSize(1);
    }

    @Test
    void usuarioDesativadoNaoRecebe() throws Exception {
        belowMinimum(unit);
        managerUser.deactivate();
        stockSummaryService.sendToday();
        assertThat(channel.sentTo("gerente@pizzaria.com")).isEmpty();
    }

    @Test
    void corpoSemOCampoResponde400EmVezDeDesligar() throws Exception {
        mockMvc.perform(putJson("/api/me/notifications", "{}").cookie(manager)).andExpect(status().isBadRequest());
    }

    // ---------- apoio ----------

    private StockSummaryDelivery delivery() {
        return deliveryRepository.findByUserIdAndSummaryDate(managerUser.getId(), TODAY).orElseThrow();
    }

    /** Ingrediente novo com saldo de 1 kg e mínimo de 5 kg. */
    private void belowMinimum(UUID unitId) throws Exception {
        UUID ingredient = catalog.ingredient("Mussarela", MeasureUnit.KG).getId();
        mockMvc.perform(postJson("/api/units/" + unitId + "/movements/adjustments", """
                { "ingredientId": "%s", "countedQuantity": { "amount": 1, "unit": "KG" }, "reason": "contagem" }
                """.formatted(ingredient)).cookie(admin)).andExpect(status().isCreated());
        mockMvc.perform(putJson("/api/units/" + unitId + "/stock/" + ingredient + "/minimum", """
                { "minimum": { "amount": 5, "unit": "KG" } }
                """).cookie(admin)).andExpect(status().isOk());
    }
}
