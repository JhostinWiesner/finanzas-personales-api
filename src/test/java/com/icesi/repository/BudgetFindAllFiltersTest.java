package com.icesi.repository;

import com.icesi.config.ClockConfig;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Budget;
import com.icesi.model.Category;
import com.icesi.service.OwnershipLookup;
import com.icesi.service.impl.BudgetServiceImpl;
import com.icesi.util.BusinessClock;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@Import({BudgetServiceImpl.class, OwnershipLookup.class, BusinessClock.class, ClockConfig.class})
@DisplayName("Filtros de BudgetServiceImpl.findAll contra la base de datos")
class BudgetFindAllFiltersTest {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private BudgetServiceImpl service;

    private AccessAccount owner;
    private AccessAccount otherUser;
    private Budget octoberFood;
    private Budget octoberTransport;
    private Budget novemberFood;
    private Budget octoberFood2025;

    @BeforeEach
    void setUp() {
        owner = persistUser("dueno.filtros.presupuesto@icesi.edu.co");
        otherUser = persistUser("otro.filtros.presupuesto@icesi.edu.co");
        Category food = entityManager.persist(Category.builder().name("Alimentación de prueba").type('G').build());
        Category transport = entityManager.persist(Category.builder().name("Transporte de prueba").type('G').build());

        octoberTransport = persistBudget(owner, transport, 10, 2026);
        octoberFood = persistBudget(owner, food, 10, 2026);
        novemberFood = persistBudget(owner, food, 11, 2026);
        octoberFood2025 = persistBudget(owner, food, 10, 2025);
        persistBudget(otherUser, food, 10, 2026);
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("CA-01: sin filtros devuelve solo los presupuestos del usuario, del más reciente al más antiguo")
    void withoutFilters() {
        List<Budget> result = service.findAll(owner.getId(), null, null);

        assertEquals(List.of(novemberFood.getId(), octoberFood.getId(), octoberTransport.getId(),
                octoberFood2025.getId()), ids(result));
    }

    @Test
    @DisplayName("CA-02: el filtro por mes y año devuelve solo ese periodo, ordenado por nombre de categoría")
    void byMonthAndYear() {
        List<Budget> result = service.findAll(owner.getId(), 10, 2026);

        assertEquals(List.of(octoberFood.getId(), octoberTransport.getId()), ids(result));
    }

    @Test
    @DisplayName("CA-02: el filtro solo por año devuelve todos los meses de ese año")
    void byYearOnly() {
        List<Budget> result = service.findAll(owner.getId(), null, 2026);

        assertEquals(List.of(novemberFood.getId(), octoberFood.getId(), octoberTransport.getId()), ids(result));
    }

    @Test
    @DisplayName("CA-02: el filtro solo por mes devuelve ese mes de todos los años")
    void byMonthOnly() {
        List<Budget> result = service.findAll(owner.getId(), 10, null);

        assertEquals(List.of(octoberFood.getId(), octoberTransport.getId(), octoberFood2025.getId()), ids(result));
    }

    @Test
    @DisplayName("RN-01: no devuelve presupuestos de otro usuario")
    void excludesOtherUsers() {
        List<Budget> result = service.findAll(otherUser.getId(), 10, 2026);

        List<Long> ownerBudgetIds = List.of(octoberFood.getId(), octoberTransport.getId(),
                novemberFood.getId(), octoberFood2025.getId());
        assertEquals(1, result.size());
        assertTrue(ids(result).stream().noneMatch(ownerBudgetIds::contains));
    }

    @Test
    @DisplayName("CA-02: un periodo sin presupuestos devuelve una lista vacía")
    void emptyPeriod() {
        assertTrue(service.findAll(owner.getId(), 12, 2026).isEmpty());
    }

    @Test
    @DisplayName("CA-09: un mes inválido lanza ValidationException antes de consultar")
    void invalidMonth() {
        assertThrows(ValidationException.class, () -> service.findAll(owner.getId(), 13, 2026));
    }

    private List<Long> ids(List<Budget> budgets) {
        return budgets.stream().map(Budget::getId).toList();
    }

    private AccessAccount persistUser(String email) {
        return entityManager.persist(AccessAccount.builder()
                .email(email)
                .passwordHash("hash")
                .fullName("Usuario de prueba")
                .status('A')
                .registrationDate(LocalDate.of(2026, 1, 1))
                .build());
    }

    private Budget persistBudget(AccessAccount budgetOwner, Category category, int month, int year) {
        return entityManager.persist(Budget.builder()
                .accessAccount(budgetOwner)
                .category(category)
                .month(month)
                .year(year)
                .capAmount(new BigDecimal("100000.00"))
                .build());
    }
}
