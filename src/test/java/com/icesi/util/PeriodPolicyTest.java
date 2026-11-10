package com.icesi.util;

import com.icesi.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Tests para PeriodPolicy: validación y resolución de mes y año")
class PeriodPolicyTest {

    @Test
    @DisplayName("Constructor privado lanza UnsupportedOperationException")
    void privateConstructorThrows() throws Exception {
        Constructor<PeriodPolicy> constructor = PeriodPolicy.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        InvocationTargetException thrown = assertThrows(InvocationTargetException.class, constructor::newInstance);

        assertInstanceOf(UnsupportedOperationException.class, thrown.getCause());
    }

    @Test
    @DisplayName("RN-09: la zona del negocio es America/Bogota")
    void businessZoneIsBogota() {
        assertEquals(ZoneId.of("America/Bogota"), BusinessClock.ZONE);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {"1, 1000", "12, 9999", "null, null", "6, null", "null, 2026"})
    @DisplayName("RN-13: acepta los límites de mes y año y los valores nulos")
    void acceptsValidPeriods(Integer month, Integer year) {
        assertDoesNotThrow(() -> PeriodPolicy.validate(month, year));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 13, -1})
    @DisplayName("RN-13: rechaza un mes fuera de 1 a 12")
    void rejectsInvalidMonth(int month) {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> PeriodPolicy.validate(month, 2026));

        assertEquals("El mes debe estar entre 1 y 12.", exception.getMessage());
    }

    @ParameterizedTest
    @ValueSource(ints = {99, 999, 10000})
    @DisplayName("RN-13: rechaza un año que no tiene 4 dígitos")
    void rejectsInvalidYear(int year) {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> PeriodPolicy.validate(10, year));

        assertEquals("El año debe tener 4 dígitos.", exception.getMessage());
    }

    @Test
    @DisplayName("RN-13: con mes y año inválidos informa primero el mes")
    void reportsMonthFirst() {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> PeriodPolicy.validate(13, 26));

        assertEquals("El mes debe estar entre 1 y 12.", exception.getMessage());
    }

    @Test
    @DisplayName("resolve conserva el mes y el año recibidos")
    void resolveKeepsGivenValues() {
        assertEquals(YearMonth.of(2025, 2), PeriodPolicy.resolve(2, 2025, clockAt("2026-03-15T03:00:00Z")));
    }

    @Test
    @DisplayName("RN-09 / RN-13: resolve completa con el mes y el año en curso lo que llega nulo")
    void resolveFillsMissingValues() {
        BusinessClock clock = clockAt("2026-03-15T03:00:00Z");

        assertEquals(YearMonth.of(2026, 3), PeriodPolicy.resolve(null, null, clock));
        assertEquals(YearMonth.of(2026, 2), PeriodPolicy.resolve(2, null, clock));
        assertEquals(YearMonth.of(2025, 3), PeriodPolicy.resolve(null, 2025, clock));
    }

    @Test
    @DisplayName("CA-04 / CA-07: a las 23:30 del último día del mes en Bogotá, resolve sigue en ese mes aunque UTC ya esté en el siguiente")
    void resolveKeepsMonthUntilBogotaMidnight() {
        assertEquals(YearMonth.of(2026, 3), PeriodPolicy.resolve(null, null, clockAt("2026-04-01T04:30:00Z")));
        assertEquals(YearMonth.of(2026, 4), PeriodPolicy.resolve(null, null, clockAt("2026-04-01T05:00:00Z")));
    }

    @Test
    @DisplayName("RN-04: resolve con mes y año completos no depende del reloj")
    void resolveWithBothValuesIgnoresClock() {
        assertEquals(YearMonth.of(2025, 2), PeriodPolicy.resolve(2, 2025, clockAt("2031-12-31T23:59:59Z")));
    }

    private static BusinessClock clockAt(String utcInstant) {
        return new BusinessClock(Clock.fixed(Instant.parse(utcInstant), ZoneOffset.UTC));
    }
}
