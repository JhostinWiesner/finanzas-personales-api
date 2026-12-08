package com.icesi.postgres;

import com.icesi.util.BusinessClock;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.containsString;

@DisplayName("PostgreSQL: recorrido completo con el perfil prod")
class PostgresJourneyTest extends PostgresTestBase {

    private static final String VISITOR = "visitor@journey.test";

    @Autowired
    private MockMvc mockMvc;

    private String token;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        register(registry, "journey_test");
    }

    private String call(MockHttpServletRequestBuilder request, String body, int expected) throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request).andExpect(status().is(expected)).andReturn().getResponse().getContentAsString();
    }

    private String read(String url) throws Exception {
        return call(get(url), null, 200);
    }

    private long create(String url, String body) throws Exception {
        return ((Number) JsonPath.read(call(post(url), body, 201), "$.id")).longValue();
    }

    private static void assertAmount(String expected, String json, String path) {
        Object value = JsonPath.read(json, path);
        assertEquals(0, new BigDecimal(expected).compareTo(new BigDecimal(value.toString())), path + " = " + value);
    }

    private void transaction(long account, long category, String amount, LocalDate date) throws Exception {
        create("/rest/transactions", """
                {"financialAccountId": %d, "categoryId": %d, "amount": %s, "date": "%s"}
                """.formatted(account, category, amount, date));
    }

    @Test
    @DisplayName("CA-05 / CA-11: registro, finanzas, ahorro y reportes dan los montos esperados en PostgreSQL")
    void fullJourney() throws Exception {
        LocalDate today = LocalDate.now(BusinessClock.ZONE);
        int month = today.getMonthValue() - 1;

        call(post("/rest/public/auth/register"), """
                {"email": "%s", "fullName": "Visitor", "password": "Visitor123", "confirmPassword": "Visitor123",
                 "currencyCode": "COP"}
                """.formatted(VISITOR), 201);
        token = JsonPath.read(call(post("/rest/public/auth/login"),
                "{\"email\": \"" + VISITOR + "\", \"password\": \"Visitor123\"}", 200), "$.accessToken");

        // Catálogos de V2: tipo de cuenta 1 y categorías globales 1 (Alimentación), 2 (Transporte) y 3 (Nómina).
        long account = create("/rest/accounts",
                "{\"accountTypeId\": 1, \"name\": \"Ahorros\", \"initialBalance\": 1000000}");
        long coffee = create("/rest/categories", "{\"name\": \"Cafés\", \"type\": \"G\"}");
        transaction(account, 3, "500000", today);
        transaction(account, 1, "120000", today);
        transaction(account, 2, "30000", today);

        long recurring = create("/rest/recurring-transactions", """
                {"financialAccountId": %d, "categoryId": %d, "name": "Café mensual", "amount": 20000,
                 "frequency": "M", "cutoffDate": "%s", "nextDate": "%s"}
                """.formatted(account, coffee, today.minusMonths(1), today));
        call(post("/rest/recurring-transactions/" + recurring + "/confirm"), """
                {"amount": 20000, "date": "%s", "occurrence": "%s"}
                """.formatted(today, today), 201);

        String expenses = read("/rest/transactions?type=G&sort=amount,desc&from=" + today + "&to=" + today
                + "&accountId=" + account);
        assertEquals(3, (int) JsonPath.read(expenses, "$.page.totalElements"));
        assertAmount("120000", expenses, "$.content[0].amount");

        long budget = create("/rest/budgets", """
                {"categoryId": 1, "month": %d, "year": %d, "capAmount": 200000}
                """.formatted(today.getMonthValue(), today.getYear()));
        String execution = read("/rest/budgets/" + budget + "/execution");
        assertAmount("120000", execution, "$.consumedAmount");
        assertAmount("80000", execution, "$.availableAmount");
        assertAmount("60", execution, "$.percentage");
        read("/rest/budgets?month=" + today.getMonthValue() + "&year=" + today.getYear());

        long debt = create("/rest/debts", """
                {"counterparty": "Banco", "type": "D", "totalAmount": 300000, "originDate": "%s", "dueDate": "%s"}
                """.formatted(today, today.plusDays(10)));
        create("/rest/debts/" + debt + "/payments", "{\"amount\": 100000, \"date\": \"" + today + "\"}");
        assertAmount("200000", read("/rest/debts/" + debt + "/balance"), "$.pendingAmount");
        assertAmount("200000", read("/rest/debts/summary"), "$.totalOwed");

        long plan = create("/rest/savings-plans", """
                {"name": "Viaje", "targetAmount": 600000, "targetDate": "%s", "shared": "N"}
                """.formatted(today.plusMonths(6)));
        create("/rest/savings-plans/" + plan + "/contributions", """
                {"financialAccountId": %d, "amount": 50000, "date": "%s"}
                """.formatted(account, today));
        String progress = read("/rest/savings-plans/" + plan + "/progress");
        assertAmount("50000", progress, "$.accumulatedAmount");
        assertAmount("550000", progress, "$.remainingAmount");
        read("/rest/savings-plans");

        // 1.000.000 + 500.000 - 170.000 de gastos - 50.000 aportados.
        assertAmount("1280000", read("/rest/accounts/" + account + "/balance"), "$.currentBalance");
        assertAmount("1280000", read("/rest/accounts/balance"), "$.totalBalance");

        String summary = read("/rest/reports/monthly-summary");
        assertAmount("500000", summary, "$.totalIncome");
        assertAmount("170000", summary, "$.totalExpense");
        assertAmount("330000", summary, "$.balance");
        assertAmount("120000", summary, "$.budgets[0].consumedAmount");
        assertAmount("200000", summary, "$.upcomingDebts[0].pendingAmount");
        String distribution = read("/rest/reports/expenses-by-category");
        assertAmount("170000", distribution, "$.totalExpense");
        assertEquals("Alimentación", JsonPath.read(distribution, "$.categories[0].categoryName"));
        String comparison = read("/rest/reports/income-vs-expenses");
        assertAmount("500000", comparison, "$.months[" + month + "].totalIncome");
        assertAmount("170000", comparison, "$.months[" + month + "].totalExpense");
        String savings = read("/rest/reports/savings-evolution");
        assertAmount("50000", savings, "$.months[" + month + "].contributed");
        assertAmount("50000", savings, "$.months[" + month + "].accumulated");
    }

    @Test
    @DisplayName("CA-05 / CA-07: la cuenta inicial entra al panel y la búsqueda de cuentas funciona en PostgreSQL")
    void panelSearch() throws Exception {
        MockHttpSession session = (MockHttpSession) mockMvc.perform(post("/mvc/auth/login").with(csrf())
                        .param("email", ADMIN_EMAIL).param("password", ADMIN_PASSWORD))
                .andExpect(status().is3xxRedirection())
                .andReturn().getRequest().getSession(false);

        mockMvc.perform(get("/mvc/admin/users").session(session)
                        .param("q", "OWN").param("roleName", "ADMIN").param("status", "A"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(ADMIN_EMAIL)));
    }

    @Test
    @DisplayName("CA-23: detrás del proxy HTTPS las redirecciones del panel no vuelven a http")
    void redirectsStayOnHttps() throws Exception {
        String location = mockMvc.perform(get("/mvc")
                        .header("X-Forwarded-Proto", "https")
                        .header("X-Forwarded-Host", "app.example.com"))
                .andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getRedirectedUrl();

        assertTrue(location.startsWith("https://app.example.com/"), location);
    }
}
