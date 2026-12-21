package br.com.easyinventory.shared.time;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * O relógio e o fuso da pizzaria, num lugar só.
 *
 * O banco guarda instantes (timestamptz), que não têm fuso. Mas "o dia 21" da pizzaria
 * começa à meia-noite de São Paulo, não à meia-noite UTC (que é 21h do dia anterior). Os
 * relatórios e a auditoria filtram por dia, então precisam saber o fuso: ele vem de
 * app.time-zone.
 *
 * O Clock como bean deixa "hoje" trocável em teste, em vez de cada classe chamar
 * LocalDate.now() por conta própria.
 */
@Configuration
public class TimeConfig {

    @Bean
    public Clock clock(@Value("${app.time-zone}") ZoneId zone) {
        return Clock.system(zone);
    }
}
