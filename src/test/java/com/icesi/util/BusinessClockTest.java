package com.icesi.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Tests para BusinessClock: hoy y mes en curso en la zona de negocio")
class BusinessClockTest {

    @Autowired
    private Clock systemClock;

    @Autowired
    private BusinessClock businessClock;

    private static BusinessClock at(String utcInstant) {
        return new BusinessClock(Clock.fixed(Instant.parse(utcInstant), ZoneOffset.UTC));
    }

    @Test
    @DisplayName("RN-01 / RN-06: la zona de negocio es America/Bogota")
    void zoneIsBogota() {
        assertEquals(ZoneId.of("America/Bogota"), BusinessClock.ZONE);
    }

    @Test
    @DisplayName("CA-01: a las 22:00 de Bogotá, cuando UTC ya está en el día siguiente, hoy es el día anterior")
    void todayAtTenPmBogota() {
        assertEquals(LocalDate.of(2026, 3, 14), at("2026-03-15T03:00:00Z").today());
    }

    @Test
    @DisplayName("CA-07: 23:59:59 de Bogotá sigue siendo el mismo día")
    void todayAtLastSecond() {
        assertEquals(LocalDate.of(2026, 3, 14), at("2026-03-15T04:59:59Z").today());
    }

    @Test
    @DisplayName("CA-07: 00:00:00 de Bogotá ya es el día siguiente")
    void todayAtMidnight() {
        assertEquals(LocalDate.of(2026, 3, 15), at("2026-03-15T05:00:00Z").today());
    }

    @Test
    @DisplayName("CA-04 / CA-07: a las 23:30 del último día del mes de Bogotá el mes en curso no avanza")
    void currentMonthBeforeMonthChange() {
        assertEquals(YearMonth.of(2026, 3), at("2026-04-01T04:30:00Z").currentMonth());
    }

    @Test
    @DisplayName("CA-04 / CA-07: a las 00:00 del primer día del mes de Bogotá el mes en curso avanza")
    void currentMonthAfterMonthChange() {
        assertEquals(YearMonth.of(2026, 4), at("2026-04-01T05:00:00Z").currentMonth());
    }

    @Test
    @DisplayName("RN-06: un Clock en otra zona se normaliza a la zona de negocio")
    void otherZoneIsNormalized() {
        Instant instant = Instant.parse("2026-03-15T03:00:00Z");
        BusinessClock fromTokyo = new BusinessClock(Clock.fixed(instant, ZoneId.of("Asia/Tokyo")));
        assertEquals(at("2026-03-15T03:00:00Z").today(), fromTokyo.today());
        assertEquals(LocalDate.of(2026, 3, 14), fromTokyo.today());
    }

    @Test
    @DisplayName("HU-02: el contexto de Spring expone Clock y BusinessClock, y hoy coincide con la zona de negocio")
    void contextExposesBeans() {
        assertNotNull(systemClock);
        assertEquals(LocalDate.now(BusinessClock.ZONE), businessClock.today());
    }
}
