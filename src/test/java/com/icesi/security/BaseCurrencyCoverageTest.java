package com.icesi.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.util.ClassUtils;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("RN-11: todo controlador de una ruta financiera exige la moneda base")
class BaseCurrencyCoverageTest {

    private static final List<String> FINANCE_PREFIXES = List.of("/rest/accounts", "/rest/transactions",
            "/rest/recurring-transactions", "/rest/budgets", "/rest/debts", "/rest/savings-plans", "/rest/reports");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Test
    @DisplayName("CA-27 / CA-28: están anotados exactamente los controladores de las rutas financieras")
    void everyFinanceControllerIsAnnotated() {
        Set<String> finance = new TreeSet<>();
        Set<String> annotated = new TreeSet<>();

        handlerMapping.getHandlerMethods().forEach((info, handler) -> {
            Class<?> type = ClassUtils.getUserClass(handler.getBeanType());
            if (!type.getPackageName().equals("com.icesi.controller.rest")) {
                return;
            }
            boolean financeRoute = info.getPatternValues().stream()
                    .anyMatch(path -> FINANCE_PREFIXES.stream()
                            .anyMatch(prefix -> path.equals(prefix) || path.startsWith(prefix + "/")));
            if (financeRoute) {
                finance.add(type.getSimpleName());
            }
            if (type.isAnnotationPresent(RequiresBaseCurrency.class)) {
                annotated.add(type.getSimpleName());
            }
        });

        assertTrue(finance.size() >= 10, finance.toString());
        assertEquals(finance, annotated);
    }
}
