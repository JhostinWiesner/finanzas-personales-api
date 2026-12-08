package com.icesi.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("prod: variables de entorno obligatorias")
class ProdEnvironmentCheckTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(ProdEnvironmentCheck.class);

    /** Las cuatro variables con valor, salvo la indicada, que queda con {@code replacement}. */
    private static String[] variables(String except, String replacement) {
        String[] values = ProdEnvironmentCheck.REQUIRED.stream()
                .map(name -> name + "=" + (name.equals(except) ? replacement : "value"))
                .toArray(String[]::new);
        String[] all = Arrays.copyOf(values, values.length + 1);
        all[values.length] = "spring.profiles.active=prod";
        return all;
    }

    @ParameterizedTest
    @ValueSource(strings = {"DB_URL", "DB_USER", "DB_PASSWORD", "JWT_SECRET"})
    @DisplayName("CA-13 y CA-35: sin una variable (o en blanco) el arranque falla y la nombra")
    void failsNamingTheMissingVariable(String name) {
        for (String blank : new String[]{"", "   "}) {
            runner.withPropertyValues(variables(name, blank)).run(context -> {
                Throwable failure = context.getStartupFailure();
                assertNotNull(failure);
                assertTrue(failure.getMessage().contains(name), failure.getMessage());
            });
        }
    }

    @Test
    @DisplayName("CA-35: el mensaje nombra todas las que faltan")
    void namesEveryMissingVariable() {
        runner.withPropertyValues("spring.profiles.active=prod", "DB_URL=", "DB_USER=", "DB_PASSWORD=",
                "JWT_SECRET=").run(context -> {
            assertNotNull(context.getStartupFailure());
            assertTrue(context.getStartupFailure().getMessage()
                    .contains("DB_URL, DB_USER, DB_PASSWORD, JWT_SECRET"));
        });
    }

    @Test
    @DisplayName("CA-11: con las cuatro variables el arranque continúa")
    void passesWithEveryVariable() {
        runner.withPropertyValues(variables("none", "")).run(context -> assertNull(context.getStartupFailure()));
    }

    @Test
    @DisplayName("CA-13: fuera de prod no se exige nada")
    void ignoredOutsideProd() {
        runner.withPropertyValues("spring.profiles.active=dev", "DB_URL=", "JWT_SECRET=")
                .run(context -> assertNull(context.getStartupFailure()));
    }
}
