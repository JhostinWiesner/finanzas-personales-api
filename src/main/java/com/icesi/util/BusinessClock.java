package com.icesi.util;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;

/**
 * Única fuente de «hoy» y «mes en curso» para las reglas de negocio, siempre en la zona {@code America/Bogota}.
 * Los servicios no deben llamar a {@code LocalDate.now(...)}; las pruebas fijan la hora con un {@link Clock} fijo.
 */
@Component
public class BusinessClock {

    public static final ZoneId ZONE = ZoneId.of("America/Bogota");

    private final Clock clock;

    public BusinessClock(Clock clock) {
        this.clock = clock.withZone(ZONE);
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    public YearMonth currentMonth() {
        return YearMonth.now(clock);
    }
}
