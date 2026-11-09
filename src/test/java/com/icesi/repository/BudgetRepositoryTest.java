package com.icesi.repository;

import com.icesi.model.AccessAccount;
import com.icesi.model.Budget;
import com.icesi.model.Category;

import jakarta.persistence.PersistenceException;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@DisplayName("Consultas y restricciones de presupuestos")
class BudgetRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private IBudgetRepository budgetRepository;

    private AccessAccount owner;
    private AccessAccount otherUser;
    private Category food;
    private Category transport;

    @BeforeEach
    void setUp() {
        owner = persistUser("dueno.presupuesto@icesi.edu.co");
        otherUser = persistUser("otro.presupuesto@icesi.edu.co");
        food = persistCategory("Comida de prueba");
        transport = persistCategory("Transporte de prueba");
    }

    @Test
    @DisplayName("RN-01 / CA-04: un presupuesto se encuentra solo con el id de su dueño")
    void budgetIsFoundOnlyByItsOwner() {
        Budget budget = persistBudget(owner, food, 10, 2026, "400000.00");

        assertTrue(budgetRepository.findByIdAndAccessAccount_Id(budget.getId(), owner.getId()).isPresent());
        assertTrue(budgetRepository.findByIdAndAccessAccount_Id(budget.getId(), otherUser.getId()).isEmpty());
    }

    @Test
    @DisplayName("CA-01 / CA-02: findAll con Specification filtra por dueño, mes y año")
    void findAllFiltersByOwnerMonthAndYear() {
        Budget october = persistBudget(owner, food, 10, 2026, "400000.00");
        persistBudget(owner, food, 11, 2026, "300000.00");
        persistBudget(owner, transport, 10, 2025, "100000.00");
        persistBudget(otherUser, food, 10, 2026, "500000.00");

        Specification<Budget> filters = (root, query, builder) -> builder.and(
                builder.equal(root.get("accessAccount").get("id"), owner.getId()),
                builder.equal(root.<Integer>get("month"), 10),
                builder.equal(root.<Integer>get("year"), 2026));

        List<Budget> result = budgetRepository.findAll(filters, Sort.by("id"));

        assertEquals(List.of(october.getId()), result.stream().map(Budget::getId).toList());
    }

    @Test
    @DisplayName("CA-26: busca los presupuestos de un periodo solo del usuario")
    void findsBudgetsOfAPeriodOnlyForTheUser() {
        persistBudget(owner, food, 10, 2026, "400000.00");
        persistBudget(owner, transport, 10, 2026, "100000.00");
        persistBudget(owner, food, 11, 2026, "300000.00");
        persistBudget(otherUser, food, 10, 2026, "500000.00");

        assertEquals(2, budgetRepository.findByAccessAccount_IdAndMonthAndYear(owner.getId(), 10, 2026).size());
    }

    @Test
    @DisplayName("RN-10 / CA-27: existsByAccessAccount_IdAndMonthAndYear distingue meses con y sin presupuestos")
    void existsForPeriod() {
        persistBudget(owner, food, 10, 2026, "400000.00");

        assertTrue(budgetRepository.existsByAccessAccount_IdAndMonthAndYear(owner.getId(), 10, 2026));
        assertFalse(budgetRepository.existsByAccessAccount_IdAndMonthAndYear(owner.getId(), 11, 2026));
        assertFalse(budgetRepository.existsByAccessAccount_IdAndMonthAndYear(otherUser.getId(), 10, 2026));
    }

    @Test
    @DisplayName("RN-05 / CA-10: existsBy con categoría detecta el duplicado del periodo")
    void existsForCategoryAndPeriod() {
        persistBudget(owner, food, 10, 2026, "400000.00");

        assertTrue(budgetRepository.existsByAccessAccount_IdAndCategory_IdAndMonthAndYear(
                owner.getId(), food.getId(), 10, 2026));
        assertFalse(budgetRepository.existsByAccessAccount_IdAndCategory_IdAndMonthAndYear(
                owner.getId(), transport.getId(), 10, 2026));
        assertFalse(budgetRepository.existsByAccessAccount_IdAndCategory_IdAndMonthAndYear(
                owner.getId(), food.getId(), 11, 2026));
    }

    @Test
    @DisplayName("RN-05: la restricción única rechaza dos presupuestos del mismo periodo y categoría")
    void uniqueConstraintRejectsDuplicates() {
        persistBudget(owner, food, 10, 2026, "400000.00");

        assertThrows(PersistenceException.class, () -> persistBudget(owner, food, 10, 2026, "500000.00"));
    }

    @Test
    @DisplayName("RN-06: un tope en cero es rechazado por la validación @Positive de la entidad")
    void checkConstraintRejectsZeroCap() {
        assertThrows(ConstraintViolationException.class, () -> persistBudget(owner, food, 10, 2026, "0.00"));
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

    private Category persistCategory(String name) {
        return entityManager.persist(Category.builder().name(name).type('G').build());
    }

    private Budget persistBudget(AccessAccount budgetOwner, Category category, int month, int year, String cap) {
        return entityManager.persistAndFlush(Budget.builder()
                .accessAccount(budgetOwner)
                .category(category)
                .month(month)
                .year(year)
                .capAmount(new BigDecimal(cap))
                .build());
    }
}
