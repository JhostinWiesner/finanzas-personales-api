package com.icesi.postgres;

import com.icesi.FinanzasPersonalesApplication;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("PostgreSQL: migraciones sobre una base vacía")
class PostgresSchemaTest extends PostgresTestBase {

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private Flyway flyway;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        register(registry, "schema_test");
    }

    private List<String> strings(String sql) {
        return jdbc.queryForList(sql, String.class);
    }

    @Test
    @DisplayName("CA-01: crea las tablas con sus CHECK, UNIQUE, índices y claves foráneas")
    void createsTheWholeSchema() {
        assertEquals(17, strings("SELECT table_name FROM information_schema.tables "
                + "WHERE table_schema = 'public' AND table_name <> 'flyway_schema_history'").size());
        assertEquals(List.of("ck_budgets_cap_amount_positive", "ck_debt_payments_amount_positive",
                        "ck_debts_total_amount_positive", "ck_financial_accounts_initial_balance_positive",
                        "ck_plan_contributions_amount_positive", "ck_plan_participants_individual_goal_positive",
                        "ck_recurring_transactions_amount_positive", "ck_savings_plans_target_amount_positive",
                        "ck_transactions_amount_positive"),
                strings("SELECT conname FROM pg_constraint WHERE contype = 'c' AND conname LIKE 'ck\\_%' "
                        + "ORDER BY conname"));
        assertTrue(strings("SELECT conname FROM pg_constraint WHERE contype = 'u'").containsAll(List.of(
                "uq_budgets_account_category_period", "uq_categories_account_name",
                "uq_plan_participants_plan_account", "uq_access_accounts_email")));
        assertTrue(strings("SELECT indexname FROM pg_indexes WHERE schemaname = 'public'")
                .containsAll(List.of("idx_transactions_account_date", "idx_plan_contributions_account")));
        assertEquals(22, strings("SELECT conname FROM pg_constraint WHERE contype = 'f'").size());
    }

    @Test
    @DisplayName("CA-02 / CA-36 / RN-03 / RN-04: solo catálogos y la cuenta inicial, sin datos de demo")
    void containsOnlyTheCatalogs() {
        assertEquals(List.of("ADMIN", "USER"), strings("SELECT name FROM roles ORDER BY id"));
        assertEquals(List.of("ADMIN:CATALOG_ADMIN", "ADMIN:PERMISSIONS_WRITE", "ADMIN:ROLES_READ",
                        "ADMIN:ROLES_WRITE", "ADMIN:USER_READ", "ADMIN:USER_WRITE", "USER:FINANCE_READ",
                        "USER:FINANCE_WRITE", "USER:SAVINGS_MANAGE"),
                strings("SELECT r.name || ':' || p.name FROM role_permissions rp JOIN roles r ON r.id = rp.role_id "
                        + "JOIN permissions p ON p.id = rp.permission_id ORDER BY 1"));
        assertEquals(9, strings("SELECT name FROM permissions").size());
        assertEquals(List.of("Efectivo", "Cuenta Bancaria", "Billetera Digital"),
                strings("SELECT name FROM financial_account_types ORDER BY id"));
        assertEquals(List.of("Alimentación:G", "Transporte:G", "Nómina / Salario:I", "Vivienda:G",
                        "Entretenimiento:G"),
                strings("SELECT name || ':' || type FROM categories WHERE access_account_id IS NULL ORDER BY id"));
        // La única cuenta es la inicial, creada al arrancar con las variables ADMIN_*.
        assertEquals(List.of(ADMIN_EMAIL + ":ADMIN:COP", ADMIN_EMAIL + ":USER:COP"),
                strings("SELECT a.email || ':' || r.name || ':' || s.currency_code FROM access_accounts a "
                        + "JOIN access_account_roles ar ON ar.access_account_id = a.id "
                        + "JOIN roles r ON r.id = ar.role_id "
                        + "JOIN user_settings s ON s.access_account_id = a.id ORDER BY 1"));
        for (String table : List.of("financial_accounts", "transactions",
                "recurring_transactions", "budgets", "debts", "savings_plans")) {
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class), table);
        }
    }

    @Test
    @DisplayName("CA-03: volver a migrar no aplica nada ni duplica catálogos")
    void migratingAgainDoesNothing() {
        assertEquals(0, flyway.migrate().migrationsExecuted);
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM roles", Integer.class));
    }

    @Test
    @DisplayName("CA-04: con un esquema distinto al de las entidades el arranque falla y no lo corrige")
    void refusesToStartOnADifferentSchema() {
        String url = createDatabase("broken_schema_test");
        Flyway.configure().dataSource(url, username(), password()).load().migrate();
        JdbcTemplate broken = new JdbcTemplate(new DriverManagerDataSource(url, username(), password()));
        broken.execute("ALTER TABLE debts DROP COLUMN counterparty");

        Exception failure = assertThrows(Exception.class, () -> new SpringApplicationBuilder(
                FinanzasPersonalesApplication.class)
                .run("--spring.profiles.active=prod", "--DB_URL=" + url, "--DB_USER=" + username(), "--DB_PASSWORD=" + password(),
                        "--JWT_SECRET=" + JWT_SECRET, "--server.port=0"));

        assertTrue(failure.getMessage().contains("counterparty"), failure.getMessage());
        assertEquals(0, broken.queryForObject("SELECT COUNT(*) FROM information_schema.columns "
                + "WHERE table_name = 'debts' AND column_name = 'counterparty'", Integer.class));
    }
}
