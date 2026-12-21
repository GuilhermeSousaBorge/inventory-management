package br.com.easyinventory.shared.time;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;

import br.com.easyinventory.shared.error.InvalidDataException;

/**
 * Período em dias inteiros, do jeito que a pessoa escolhe na tela: "de 1 a 31 de
 * dezembro", com os dois dias incluídos.
 *
 * Tipo próprio (Object Calisthenics: valor com significado vira tipo) porque o período
 * tem regras que se repetiriam em cada relatório: início não pode passar do fim, no
 * máximo MAX_DAYS dias, e o padrão são os últimos DEFAULT_DAYS dias.
 *
 * O banco compara instantes, então start() e end() convertem os dias para o fuso da
 * pizzaria e devolvem o intervalo semiaberto [start, end): de 00:00 do primeiro dia até
 * 00:00 do dia seguinte ao último. Assim nada que aconteceu às 23:59:59.999 fica de fora
 * e nada da meia-noite do dia seguinte entra.
 */
public record DateRange(LocalDate from, LocalDate to, ZoneId zone) {

    public static final int MAX_DAYS = 366;
    public static final int DEFAULT_DAYS = 30;

    public DateRange {
        if (from.isAfter(to)) {
            throw new InvalidDataException("A data inicial precisa ser anterior ou igual à final", "INVALID_PERIOD");
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_DAYS) {
            throw new InvalidDataException("O período pode ter no máximo %d dias".formatted(MAX_DAYS),
                    "INVALID_PERIOD");
        }
    }

    /**
     * Monta o período a partir dos parâmetros da requisição, que podem vir vazios: sem
     * fim, o fim é hoje; sem início, os DEFAULT_DAYS dias que terminam no fim.
     */
    public static DateRange of(LocalDate from, LocalDate to, Clock clock) {
        LocalDate end = to == null ? LocalDate.now(clock) : to;
        LocalDate start = from == null ? end.minusDays(DEFAULT_DAYS - 1L) : from;
        return new DateRange(start, end, clock.getZone());
    }

    /** 00:00 do primeiro dia, no fuso da pizzaria (inclusive). */
    public ZonedDateTime start() {
        return from.atStartOfDay(zone);
    }

    /** 00:00 do dia seguinte ao último (exclusive). */
    public ZonedDateTime end() {
        return to.plusDays(1).atStartOfDay(zone);
    }
}
