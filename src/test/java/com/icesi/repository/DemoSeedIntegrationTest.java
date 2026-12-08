package com.icesi.repository;

import com.icesi.model.AccessAccount;
import com.icesi.model.Debt;
import com.icesi.model.RecurringTransaction;
import com.icesi.service.IBalanceService;
import com.icesi.service.IBudgetService;
import com.icesi.service.IReportService;
import com.icesi.service.result.BudgetAlertLevel;
import com.icesi.service.result.BudgetExecution;
import com.icesi.service.result.MonthlyIncomeExpense;
import com.icesi.service.result.MonthlySummary;
import com.icesi.util.BusinessClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Comprueba la semilla de demo sobre una base propia, para que ninguna otra prueba la altere. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:demo-seed;DB_CLOSE_DELAY=-1;MODE=PostgreSQL")
@Transactional
@DisplayName("data.sql: datos de demo relativos a hoy")
class DemoSeedIntegrationTest {

    @Autowired
    private IAccessAccountRepository accounts;
    @Autowired
    private IFinancialAccountRepository financialAccounts;
    @Autowired
    private IDebtRepository debts;
    @Autowired
    private IRecurringTransactionRepository recurring;
    @Autowired
    private IPlanParticipantRepository participants;
    @Autowired
    private IReportService reports;
    @Autowired
    private IBudgetService budgets;
    @Autowired
    private IBalanceService balances;
    @Autowired
    private BusinessClock clock;
    @Autowired
    private JdbcTemplate jdbc;

    private AccessAccount account(String email) {
        return accounts.findByEmail(email).orElseThrow();
    }

    private Long laura() {
        return account("laura.perez@example.com").getId();
    }

    @Test
    @DisplayName("CA-16: el mes en curso tiene ingresos, gastos y balance distintos de cero")
    void currentMonthHasActivity() {
        MonthlySummary summary = reports.getMonthlySummary(laura());

        assertTrue(summary.totalIncome().signum() > 0);
        assertTrue(summary.totalExpense().signum() > 0);
        assertTrue(summary.balance().signum() != 0);
    }

    @Test
    @DisplayName("CA-17: hay presupuestos del mes en OK, NEAR y EXCEEDED")
    void budgetsCoverEveryAlertLevel() {
        YearMonth month = clock.currentMonth();
        Set<BudgetAlertLevel> levels = budgets.getExecutions(laura(), month.getMonthValue(), month.getYear())
                .stream().map(BudgetExecution::alertLevel).collect(Collectors.toSet());

        assertEquals(Set.of(BudgetAlertLevel.OK, BudgetAlertLevel.NEAR, BudgetAlertLevel.EXCEEDED), levels);
    }

    @Test
    @DisplayName("CA-18: el mes en curso y los 11 anteriores tienen ingresos y gastos, y hay aportes en varios")
    void twelveMonthsOfHistory() {
        Long laura = laura();
        int monthsWithContributions = 0;
        for (int back = 0; back < 12; back++) {
            YearMonth month = clock.currentMonth().minusMonths(back);
            MonthlyIncomeExpense totals = reports.getIncomeExpenseComparison(laura, month.getYear())
                    .months().get(month.getMonthValue() - 1);
            assertTrue(totals.totalIncome().signum() > 0, "sin ingresos en " + month);
            assertTrue(totals.totalExpense().signum() > 0, "sin gastos en " + month);
            if (reports.getSavingsEvolution(laura, month.getYear()).months()
                    .get(month.getMonthValue() - 1).contributed().signum() > 0) {
                monthsWithContributions++;
            }
        }
        assertTrue(monthsWithContributions >= 6, "meses con aportes: " + monthsWithContributions);
    }

    @Test
    @DisplayName("CA-19: hay una deuda vencida y otra por vencer, y un recurrente atrasado y otro de esta semana")
    void debtsAndRecurringNearToday() {
        LocalDate today = clock.today();
        Long laura = laura();
        List<LocalDate> dueDates = debts.findAll().stream()
                .filter(debt -> debt.getAccessAccount().getId().equals(laura) && debt.getStatus() == 'P')
                .map(Debt::getDueDate).toList();
        assertTrue(dueDates.stream().anyMatch(date -> date.isBefore(today)));
        assertTrue(dueDates.stream().anyMatch(date -> !date.isBefore(today) && !date.isAfter(today.plusDays(30))));

        List<LocalDate> nextDates = recurring.findAll().stream()
                .filter(item -> item.getFinancialAccount().getAccessAccount().getId().equals(laura)
                        && item.getStatus() == 'A')
                .map(RecurringTransaction::getNextDate).toList();
        assertTrue(nextDates.stream().anyMatch(date -> date.isBefore(today)));
        assertTrue(nextDates.stream().anyMatch(date -> !date.isBefore(today) && !date.isAfter(today.plusDays(7))));
    }

    @Test
    @DisplayName("CA-20: la segunda cuenta de demo tiene una invitación pendiente")
    void pendingInvitation() {
        Long mateo = account("mateo.rios@example.com").getId();

        assertEquals(1, participants.findByAccessAccountIdAndStatus(mateo, "invited").size());
    }

    @Test
    @DisplayName("CA-21: las cuentas semilla usan example.com y las que usan finanzas tienen moneda")
    void seededAccounts() {
        assertEquals(Set.of("admin@example.com", "laura.perez@example.com", "mateo.rios@example.com",
                        "sin.permisos@example.com", "camilo.inactivo@example.com"),
                accounts.findAll().stream().map(AccessAccount::getEmail).collect(Collectors.toSet()));
        assertEquals("COP", account("laura.perez@example.com").getUserSettings().getCurrencyCode());
        assertEquals("COP", account("mateo.rios@example.com").getUserSettings().getCurrencyCode());
    }

    @Test
    @DisplayName("RN-06: ningún saldo queda negativo ni hay movimientos, abonos o aportes futuros")
    void respectsBusinessRules() {
        financialAccounts.findAll().forEach(financial -> {
            BigDecimal balance = balances
                    .getBalance(financial.getAccessAccount().getId(), financial.getId()).currentBalance();
            assertTrue(balance.signum() > 0, financial.getName() + ": " + balance);
        });
        for (String table : new String[]{"transactions", "debt_payments", "plan_contributions"}) {
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE date > ?",
                    Integer.class, clock.today()), table);
        }
    }

    @Test
    @DisplayName("CA-35 / RN-06: la semilla no tiene fechas fijas ni textos de la universidad")
    void noLiteralDatesNorUniversityWording() throws IOException {
        String sql = new ClassPathResource("data.sql").getContentAsString(StandardCharsets.UTF_8);

        assertFalse(sql.matches("(?s).*'\\d{4}-\\d{2}-\\d{2}'.*"));
        assertFalse(sql.toLowerCase().contains("icesi"));
        assertFalse(sql.toLowerCase().contains("académic"));
    }

    @Test
    @DisplayName("CA-31 (prod-deploy): data.sql no inserta catálogos; los crean las migraciones")
    void seedDoesNotInsertCatalogs() throws IOException {
        String sql = new ClassPathResource("data.sql").getContentAsString(StandardCharsets.UTF_8);

        for (String table : new String[]{"roles", "permissions", "role_permissions", "financial_account_types"}) {
            assertFalse(sql.contains("INSERT INTO " + table + " "), table);
        }
        assertFalse(sql.matches("(?s).*INSERT INTO categories[^;]*VALUES \\(NULL.*"));
    }

    @Test
    @DisplayName("CA-06 (prod-deploy): cinco categorías globales, las dos propias y cada gasto en su categoría")
    void categoriesKeepTheirMeaning() {
        assertEquals(List.of("Alimentación", "Transporte", "Nómina / Salario", "Vivienda", "Entretenimiento"),
                jdbc.queryForList("SELECT name FROM categories WHERE access_account_id IS NULL ORDER BY id",
                        String.class));
        assertEquals(List.of("Gimnasio y Deporte", "Suscripciones Streaming"),
                jdbc.queryForList("SELECT name FROM categories WHERE access_account_id IS NOT NULL ORDER BY id",
                        String.class));
        assertCategoryOf("Arriendo", "Vivienda");
        assertCategoryOf("Mensualidad del gimnasio", "Gimnasio y Deporte");
        assertCategoryOf("Salidas y entretenimiento", "Entretenimiento");
        assertCategoryOf("Spotify", "Suscripciones Streaming");
        assertCategoryOf("Salario", "Nómina / Salario");
        assertEquals(List.of("Internet del hogar:Vivienda", "Membresía Gimnasio:Gimnasio y Deporte",
                        "Suscripción Spotify:Suscripciones Streaming"),
                jdbc.queryForList("SELECT r.name || ':' || c.name FROM recurring_transactions r "
                        + "JOIN categories c ON c.id = r.category_id ORDER BY r.name", String.class));
    }

    private void assertCategoryOf(String description, String category) {
        assertEquals(List.of(category), jdbc.queryForList("SELECT DISTINCT c.name FROM transactions t "
                + "JOIN categories c ON c.id = t.category_id WHERE t.description = ?", String.class, description),
                description);
    }
}
