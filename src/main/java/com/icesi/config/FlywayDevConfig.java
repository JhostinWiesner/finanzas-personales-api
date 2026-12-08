package com.icesi.config;

import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * En dev la base en memoria se rehace en cada arranque. Varios contextos de prueba y los reinicios de devtools la
 * comparten, así que sin limpiarla antes de migrar data.sql insertaría la demo dos veces.
 */
@Configuration
@Profile("dev & !prod")
public class FlywayDevConfig {

    @Bean
    FlywayMigrationStrategy cleanThenMigrate() {
        return flyway -> {
            flyway.clean();
            flyway.migrate();
        };
    }
}
