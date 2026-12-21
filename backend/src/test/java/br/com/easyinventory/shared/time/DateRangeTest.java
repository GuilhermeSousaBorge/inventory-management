package br.com.easyinventory.shared.time;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import org.junit.jupiter.api.Test;

import br.com.easyinventory.shared.error.InvalidDataException;

/** Regras do período dos relatórios e da auditoria. */
class DateRangeTest {

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    /** 21/12/2026 às 22h em São Paulo, que já é dia 22 em UTC. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-22T01:00:00Z"), SAO_PAULO);

    @Test
    void semDatasUsaOsUltimos30DiasAteHojeNoFusoDaPizzaria() {
        DateRange range = DateRange.of(null, null, CLOCK);

        assertThat(range.to()).isEqualTo(LocalDate.of(2026, 12, 21));
        assertThat(range.from()).isEqualTo(LocalDate.of(2026, 11, 22));
    }

    @Test
    void intervaloVaiDaMeiaNoiteDoPrimeiroDiaAteAMeiaNoiteDepoisDoUltimo() {
        DateRange range = DateRange.of(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1), CLOCK);

        assertThat(range.start()).isEqualTo(ZonedDateTime.of(2026, 12, 1, 0, 0, 0, 0, SAO_PAULO));
        assertThat(range.end()).isEqualTo(ZonedDateTime.of(2026, 12, 2, 0, 0, 0, 0, SAO_PAULO));
    }

    @Test
    void recusaInicioDepoisDoFim() {
        assertThatThrownBy(() -> DateRange.of(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 1), CLOCK))
                .isInstanceOf(InvalidDataException.class);
    }

    @Test
    void aceitaAte366DiasEMaisNao() {
        LocalDate end = LocalDate.of(2026, 12, 31);
        assertThat(DateRange.of(end.minusDays(365), end, CLOCK).from()).isEqualTo(end.minusDays(365));
        assertThatThrownBy(() -> DateRange.of(end.minusDays(366), end, CLOCK))
                .isInstanceOf(InvalidDataException.class);
    }
}
