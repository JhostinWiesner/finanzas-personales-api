package com.icesi.postgres;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Pruebas con el perfil prod sobre un PostgreSQL real. Un solo contenedor para toda la suite y una base distinta por
 * clase, así ninguna ve los datos de otra. Sin Docker, las clases se reportan como omitidas.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("prod")
@Testcontainers(disabledWithoutDocker = true)
abstract class PostgresTestBase {

    static final String JWT_SECRET = "cHJvZC10ZXN0LXNlY3JldC1vZi1hdC1sZWFzdC0yNTYtYml0cw==";
    static final String ADMIN_EMAIL = "owner@example.com";
    static final String ADMIN_PASSWORD = "Owner12345";

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    /** Crea una base vacía en el contenedor y apunta a ella las variables de entorno de prod. */
    static void register(DynamicPropertyRegistry registry, String database) {
        String url = createDatabase(database);
        registry.add("DB_URL", () -> url);
        registry.add("DB_USER", POSTGRES::getUsername);
        registry.add("DB_PASSWORD", POSTGRES::getPassword);
        registry.add("JWT_SECRET", () -> JWT_SECRET);
        registry.add("ADMIN_EMAIL", () -> ADMIN_EMAIL);
        registry.add("ADMIN_PASSWORD", () -> ADMIN_PASSWORD);
        registry.add("ADMIN_NAME", () -> "Owner");
        registry.add("ADMIN_CURRENCY", () -> "COP");
    }

    static synchronized String createDatabase(String database) {
        if (!POSTGRES.isRunning()) {
            POSTGRES.start();
        }
        try (Connection connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(), username(), password());
             Statement statement = connection.createStatement()) {
            statement.execute("DROP DATABASE IF EXISTS " + database);
            statement.execute("CREATE DATABASE " + database);
        } catch (SQLException e) {
            throw new IllegalStateException("Could not create database " + database, e);
        }
        return "jdbc:postgresql://" + POSTGRES.getHost() + ":" + POSTGRES.getMappedPort(5432) + "/" + database;
    }

    static String username() {
        return POSTGRES.getUsername();
    }

    static String password() {
        return POSTGRES.getPassword();
    }
}
