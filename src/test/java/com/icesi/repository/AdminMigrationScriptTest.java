package com.icesi.repository;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Prueba el script {@code docs/migracion_permisos_admin.sql} (backend-admin-permissions, HU-05) sobre la base de
 * pruebas. La semilla ya tiene el estado nuevo, así que cada caso reconstruye primero el estado anterior con
 * {@link JdbcTemplate}. Todo corre dentro de la transacción de la prueba y se revierte al terminar.
 */
@SpringBootTest
@Transactional
@DisplayName("docs/migracion_permisos_admin.sql: migración de permisos del ADMIN para bases existentes")
class AdminMigrationScriptTest {

    private static final String SCRIPT = "docs/migracion_permisos_admin.sql";
    private static final Set<String> FINANCE_AND_SAVINGS = Set.of("FINANCE_READ", "FINANCE_WRITE", "SAVINGS_MANAGE");

    @Autowired
    private DataSource dataSource;
    @Autowired
    private JdbcTemplate jdbc;

    /** Deja la base como estaba antes del feature: sin CATALOG_ADMIN y con FINANCE_* y SAVINGS_MANAGE en el ADMIN. */
    private void restorePreviousState() {
        jdbc.update("DELETE FROM role_permissions WHERE permission_id IN "
                + "(SELECT id FROM permissions WHERE name = 'CATALOG_ADMIN')");
        jdbc.update("DELETE FROM permissions WHERE name = 'CATALOG_ADMIN'");
        jdbc.update("INSERT INTO role_permissions (role_id, permission_id) "
                + "SELECT r.id, p.id FROM roles r, permissions p "
                + "WHERE r.name = 'ADMIN' AND p.name IN ('FINANCE_READ', 'FINANCE_WRITE', 'SAVINGS_MANAGE') "
                + "AND NOT EXISTS (SELECT 1 FROM role_permissions rp WHERE rp.role_id = r.id AND rp.permission_id = p.id)");
    }

    private void runScript() {
        // La conexión de DataSourceUtils es la de la transacción de la prueba: el script se revierte al terminar.
        Connection connection = DataSourceUtils.getConnection(dataSource);
        try {
            ScriptUtils.executeSqlScript(connection,
                    new EncodedResource(new FileSystemResource(SCRIPT), StandardCharsets.UTF_8),
                    false, false,
                    ScriptUtils.DEFAULT_COMMENT_PREFIX, ScriptUtils.DEFAULT_STATEMENT_SEPARATOR,
                    ScriptUtils.DEFAULT_BLOCK_COMMENT_START_DELIMITER, ScriptUtils.DEFAULT_BLOCK_COMMENT_END_DELIMITER);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    private Set<String> permissionsOf(String role) {
        return new TreeSet<>(jdbc.queryForList(
                "SELECT p.name FROM permissions p "
                        + "JOIN role_permissions rp ON rp.permission_id = p.id "
                        + "JOIN roles r ON r.id = rp.role_id WHERE r.name = ?",
                String.class, role));
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    @Test
    @DisplayName("CA-14: desde el estado anterior, el ADMIN queda con CATALOG_ADMIN y sin FINANCE_* ni SAVINGS_MANAGE; USER intacto")
    void migratesThePreviousState() {
        Set<String> userBefore = permissionsOf("USER");
        restorePreviousState();
        Set<String> adminBefore = permissionsOf("ADMIN");
        assertEquals(true, adminBefore.containsAll(FINANCE_AND_SAVINGS), "el estado simulado debe ser el anterior");
        assertEquals(false, adminBefore.contains("CATALOG_ADMIN"), "el estado simulado no tiene CATALOG_ADMIN");

        runScript();

        Set<String> admin = permissionsOf("ADMIN");
        assertEquals(true, admin.contains("CATALOG_ADMIN"));
        FINANCE_AND_SAVINGS.forEach(p -> assertEquals(false, admin.contains(p), "el ADMIN no debe conservar " + p));
        assertEquals(Set.of("CATALOG_ADMIN", "PERMISSIONS_WRITE", "ROLES_READ", "ROLES_WRITE", "USER_READ", "USER_WRITE"),
                admin);
        assertEquals(userBefore, permissionsOf("USER"), "el rol USER no se toca");
        assertEquals(true, permissionsOf("USER").containsAll(FINANCE_AND_SAVINGS));
    }

    @Test
    @DisplayName("CA-15: ejecutar el script dos veces no falla y no duplica filas")
    void isIdempotent() {
        restorePreviousState();
        runScript();
        int permissionsAfterFirst = count("permissions");
        int rolePermissionsAfterFirst = count("role_permissions");
        Set<String> adminAfterFirst = permissionsOf("ADMIN");

        assertDoesNotThrow(this::runScript);

        assertEquals(permissionsAfterFirst, count("permissions"));
        assertEquals(rolePermissionsAfterFirst, count("role_permissions"));
        assertEquals(adminAfterFirst, permissionsOf("ADMIN"));
    }

    @Test
    @DisplayName("CA-15: sobre la semilla actual (ya migrada) el script no cambia nada")
    void doesNothingOnAnAlreadyMigratedDatabase() {
        int permissionsBefore = count("permissions");
        int rolePermissionsBefore = count("role_permissions");
        Set<String> adminBefore = permissionsOf("ADMIN");

        assertDoesNotThrow(this::runScript);

        assertEquals(permissionsBefore, count("permissions"));
        assertEquals(rolePermissionsBefore, count("role_permissions"));
        assertEquals(adminBefore, permissionsOf("ADMIN"));
    }
}
