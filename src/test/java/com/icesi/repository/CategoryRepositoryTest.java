package com.icesi.repository;

import com.icesi.model.AccessAccount;
import com.icesi.model.Category;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@DisplayName("Consultas de categorías")
class CategoryRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private ICategoryRepository categoryRepository;

    private AccessAccount owner;
    private AccessAccount otherUser;
    private Category global;
    private Category own;
    private Category foreign;

    @BeforeEach
    void setUp() {
        owner = persistUser("dueno.categorias@icesi.edu.co");
        otherUser = persistUser("otro.categorias@icesi.edu.co");
        global = persistCategory(null, "Zapatos global", 'G');
        own = persistCategory(owner, "Becas propia", 'I');
        foreign = persistCategory(otherUser, "Ajena", 'G');
        entityManager.flush();
    }

    @Test
    @DisplayName("CA-41 / RN-23: findVisible incluye globales y propias ordenadas por nombre y excluye las de otro usuario")
    void findVisibleIncludesGlobalAndOwn() {
        List<Category> result = categoryRepository.findVisible(owner.getId());

        List<String> names = result.stream().map(Category::getName).toList();
        assertTrue(result.contains(global));
        assertTrue(result.contains(own));
        assertFalse(result.contains(foreign));
        assertTrue(result.stream().allMatch(c -> c.getAccessAccount() == null
                || c.getAccessAccount().getId().equals(owner.getId())));
        assertEquals(names.stream().sorted().toList(), names);
    }

    @Test
    @DisplayName("CA-42: findVisibleByType filtra por ingreso (I) o gasto (G)")
    void findVisibleByTypeFilters() {
        List<Category> income = categoryRepository.findVisibleByType(owner.getId(), 'I');
        List<Category> expense = categoryRepository.findVisibleByType(owner.getId(), 'G');

        assertTrue(income.contains(own));
        assertFalse(income.contains(global));
        assertTrue(income.stream().allMatch(c -> c.getType() == 'I'));
        assertTrue(expense.contains(global));
        assertFalse(expense.contains(own));
        assertFalse(expense.contains(foreign));
        assertTrue(expense.stream().allMatch(c -> c.getType() == 'G'));
    }

    @Test
    @DisplayName("RN-15: nombre entre globales sin distinguir mayúsculas; no ve las propias")
    void globalNameExists() {
        assertTrue(categoryRepository.existsByAccessAccountIsNullAndNameIgnoreCase("zapatos GLOBAL"));
        assertFalse(categoryRepository.existsByAccessAccountIsNullAndNameIgnoreCase("Becas propia"));
        assertFalse(categoryRepository.existsByAccessAccountIsNullAndNameIgnoreCase("Inexistente"));
    }

    @Test
    @DisplayName("RN-15: con IdNot la global excluye su propio registro")
    void globalNameExistsExcludingId() {
        assertFalse(categoryRepository
                .existsByAccessAccountIsNullAndNameIgnoreCaseAndIdNot("Zapatos global", global.getId()));
        assertTrue(categoryRepository
                .existsByAccessAccountIsNullAndNameIgnoreCaseAndIdNot("Zapatos global", own.getId()));
    }

    @Test
    @DisplayName("RN-16: nombre entre las propias del usuario sin distinguir mayúsculas; no ve globales ni ajenas")
    void ownNameExists() {
        assertTrue(categoryRepository.existsByAccessAccount_IdAndNameIgnoreCase(owner.getId(), "BECAS propia"));
        assertFalse(categoryRepository.existsByAccessAccount_IdAndNameIgnoreCase(owner.getId(), "Zapatos global"));
        assertFalse(categoryRepository.existsByAccessAccount_IdAndNameIgnoreCase(owner.getId(), "Ajena"));
        assertFalse(categoryRepository.existsByAccessAccount_IdAndNameIgnoreCase(owner.getId(), "Inexistente"));
    }

    @Test
    @DisplayName("RN-16: con IdNot la propia excluye su propio registro")
    void ownNameExistsExcludingId() {
        assertFalse(categoryRepository
                .existsByAccessAccount_IdAndNameIgnoreCaseAndIdNot(owner.getId(), "Becas propia", own.getId()));
        assertTrue(categoryRepository
                .existsByAccessAccount_IdAndNameIgnoreCaseAndIdNot(owner.getId(), "Becas propia", global.getId()));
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

    private Category persistCategory(AccessAccount categoryOwner, String name, char type) {
        return entityManager.persist(Category.builder()
                .accessAccount(categoryOwner)
                .name(name)
                .type(type)
                .build());
    }
}
