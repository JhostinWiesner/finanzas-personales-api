package com.icesi.repository;

import com.icesi.config.ClockConfig;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Category;
import com.icesi.model.FinancialAccount;
import com.icesi.model.FinancialAccountType;
import com.icesi.model.Transaction;
import com.icesi.service.OwnershipLookup;
import com.icesi.service.impl.TransactionServiceImpl;
import com.icesi.util.BusinessClock;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@Import({TransactionServiceImpl.class, OwnershipLookup.class, BusinessClock.class, ClockConfig.class})
@DisplayName("Filtros y paginación de TransactionServiceImpl.findAll contra la base de datos")
class TransactionFindAllFiltersTest {

    private static final Pageable FIRST_PAGE_BY_DATE = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "date"));

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private TransactionServiceImpl service;

    private AccessAccount owner;
    private AccessAccount otherUser;
    private FinancialAccount firstAccount;
    private FinancialAccount secondAccount;
    private FinancialAccount foreignAccount;
    private Category expense;
    private Category otherExpense;
    private Category foreignCategory;
    private Transaction oct1;
    private Transaction oct5;
    private Transaction oct10;
    private Transaction oct15Income;
    private Transaction oct20;

    @BeforeEach
    void setUp() {
        owner = persistUser("dueno.filtros@icesi.edu.co");
        otherUser = persistUser("otro.filtros@icesi.edu.co");
        FinancialAccountType type = entityManager.persist(FinancialAccountType.builder().name("Tipo de prueba").build());
        firstAccount = persistAccount(owner, type, "Primera cuenta");
        secondAccount = persistAccount(owner, type, "Segunda cuenta");
        foreignAccount = persistAccount(otherUser, type, "Cuenta ajena");
        expense = entityManager.persist(Category.builder().name("Gasto de prueba").type('G').build());
        otherExpense = entityManager.persist(Category.builder().name("Otro gasto de prueba").type('G').build());
        Category income = entityManager.persist(Category.builder().name("Ingreso de prueba").type('I').build());
        foreignCategory = entityManager.persist(Category.builder()
                .accessAccount(otherUser).name("Gasto ajeno").type('G').build());

        oct1 = persistTransaction(firstAccount, expense, LocalDate.of(2026, 10, 1), "1000.00");
        oct5 = persistTransaction(secondAccount, otherExpense, LocalDate.of(2026, 10, 5), "500.00");
        oct10 = persistTransaction(secondAccount, expense, LocalDate.of(2026, 10, 10), "2000.00");
        oct15Income = persistTransaction(firstAccount, income, LocalDate.of(2026, 10, 15), "5000.00");
        oct20 = persistTransaction(firstAccount, expense, LocalDate.of(2026, 10, 20), "3000.00");
        persistTransaction(foreignAccount, foreignCategory, LocalDate.of(2026, 10, 10), "1000.00");
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("CA-01: sin filtros devuelve solo los movimientos del usuario, del más reciente al más antiguo")
    void withoutFilters() {
        Page<Transaction> result = findAll(null, null, null, null, null, FIRST_PAGE_BY_DATE);

        assertEquals(List.of(oct20.getId(), oct15Income.getId(), oct10.getId(), oct5.getId(), oct1.getId()),
                ids(result));
        assertEquals(5, result.getTotalElements());
    }

    @Test
    @DisplayName("CA-02: las páginas siguientes no repiten movimientos y los totales cubren todos los filtrados")
    void pagesDoNotRepeat() {
        Sort byDate = Sort.by(Sort.Direction.DESC, "date");

        Page<Transaction> first = findAll(null, null, null, null, null, PageRequest.of(0, 2, byDate));
        Page<Transaction> second = findAll(null, null, null, null, null, PageRequest.of(1, 2, byDate));
        Page<Transaction> third = findAll(null, null, null, null, null, PageRequest.of(2, 2, byDate));

        assertEquals(List.of(oct20.getId(), oct15Income.getId()), ids(first));
        assertEquals(List.of(oct10.getId(), oct5.getId()), ids(second));
        assertEquals(List.of(oct1.getId()), ids(third));
        assertEquals(5, first.getTotalElements());
        assertEquals(3, first.getTotalPages());
        assertEquals(2, first.getSize());
        assertEquals(1, second.getNumber());
    }

    @Test
    @DisplayName("CA-14: una página posterior a la última viene vacía y con los totales correctos")
    void pageAfterLast() {
        Page<Transaction> result = findAll(null, null, null, null, null,
                PageRequest.of(5, 2, Sort.by(Sort.Direction.DESC, "date")));

        assertTrue(result.getContent().isEmpty());
        assertEquals(5, result.getTotalElements());
        assertEquals(3, result.getTotalPages());
    }

    @Test
    @DisplayName("CA-07: el filtro por cuenta devuelve solo los movimientos de esa cuenta")
    void byAccount() {
        Page<Transaction> result = findAll(firstAccount.getId(), null, null, null, null, FIRST_PAGE_BY_DATE);

        assertEquals(List.of(oct20.getId(), oct15Income.getId(), oct1.getId()), ids(result));
    }

    @Test
    @DisplayName("CA-04: el filtro from incluye la fecha indicada y las posteriores")
    void fromDate() {
        Page<Transaction> result = findAll(null, null, null, LocalDate.of(2026, 10, 10), null, FIRST_PAGE_BY_DATE);

        assertEquals(List.of(oct20.getId(), oct15Income.getId(), oct10.getId()), ids(result));
    }

    @Test
    @DisplayName("CA-04: el filtro to incluye la fecha indicada y las anteriores")
    void toDate() {
        Page<Transaction> result = findAll(null, null, null, null, LocalDate.of(2026, 10, 10), FIRST_PAGE_BY_DATE);

        assertEquals(List.of(oct10.getId(), oct5.getId(), oct1.getId()), ids(result));
    }

    @Test
    @DisplayName("CA-04 / CA-12: cuenta y rango de un solo día combinados incluyen ambos extremos")
    void accountAndSingleDayRange() {
        LocalDate day = LocalDate.of(2026, 10, 10);

        Page<Transaction> result = findAll(secondAccount.getId(), null, null, day, day, FIRST_PAGE_BY_DATE);

        assertEquals(List.of(oct10.getId()), ids(result));
    }

    @Test
    @DisplayName("CA-05: el filtro por tipo I devuelve solo los ingresos")
    void byIncomeType() {
        Page<Transaction> result = findAll(null, null, 'I', null, null, FIRST_PAGE_BY_DATE);

        assertEquals(List.of(oct15Income.getId()), ids(result));
    }

    @Test
    @DisplayName("CA-05: el filtro por tipo G devuelve solo los gastos")
    void byExpenseType() {
        Page<Transaction> result = findAll(null, null, 'G', null, null, FIRST_PAGE_BY_DATE);

        assertEquals(List.of(oct20.getId(), oct10.getId(), oct5.getId(), oct1.getId()), ids(result));
    }

    @Test
    @DisplayName("CA-06: el filtro por categoría devuelve solo los movimientos de esa categoría")
    void byCategory() {
        Page<Transaction> result = findAll(null, otherExpense.getId(), null, null, null, FIRST_PAGE_BY_DATE);

        assertEquals(List.of(oct5.getId()), ids(result));
    }

    @Test
    @DisplayName("CA-08: fechas, tipo, categoría y cuenta combinados devuelven la intersección")
    void allFiltersCombined() {
        Page<Transaction> result = findAll(firstAccount.getId(), expense.getId(), 'G',
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), FIRST_PAGE_BY_DATE);

        assertEquals(List.of(oct20.getId(), oct1.getId()), ids(result));
    }

    @Test
    @DisplayName("CA-09: ordenar por monto ascendente")
    void sortByAmountAscending() {
        Page<Transaction> result = findAll(null, null, null, null, null,
                PageRequest.of(0, 20, Sort.by(Sort.Direction.ASC, "amount")));

        assertEquals(List.of(oct5.getId(), oct1.getId(), oct10.getId(), oct20.getId(), oct15Income.getId()),
                ids(result));
    }

    @Test
    @DisplayName("CA-09: ordenar por monto descendente")
    void sortByAmountDescending() {
        Page<Transaction> result = findAll(null, null, null, null, null,
                PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "amount")));

        assertEquals(List.of(oct15Income.getId(), oct20.getId(), oct10.getId(), oct1.getId(), oct5.getId()),
                ids(result));
    }

    @Test
    @DisplayName("CA-13 / RN-01: filtrar por la cuenta de otro usuario devuelve una página vacía")
    void foreignAccountFilter() {
        Page<Transaction> result = findAll(foreignAccount.getId(), null, null, null, null, FIRST_PAGE_BY_DATE);

        assertTrue(result.getContent().isEmpty());
        assertEquals(0, result.getTotalElements());
    }

    @Test
    @DisplayName("CA-13 / RN-01: filtrar por la categoría de otro usuario devuelve una página vacía")
    void foreignCategoryFilter() {
        Page<Transaction> result = findAll(null, foreignCategory.getId(), null, null, null, FIRST_PAGE_BY_DATE);

        assertTrue(result.getContent().isEmpty());
        assertEquals(0, result.getTotalElements());
    }

    @Test
    @DisplayName("CA-12 / RN-12: from posterior a to lanza ValidationException")
    void fromAfterTo() {
        LocalDate from = LocalDate.of(2026, 11, 1);
        LocalDate to = LocalDate.of(2026, 10, 1);

        assertThrows(ValidationException.class,
                () -> findAll(null, null, null, from, to, FIRST_PAGE_BY_DATE));
    }

    @Test
    @DisplayName("RN-01: otro usuario ve únicamente sus propios movimientos")
    void otherUserSeesOnlyOwn() {
        Page<Transaction> result = service.findAll(otherUser.getId(), null, null, null, null, null,
                FIRST_PAGE_BY_DATE);

        assertEquals(1, result.getTotalElements());
        assertEquals(foreignAccount.getId(), result.getContent().get(0).getFinancialAccount().getId());
    }

    private Page<Transaction> findAll(Long accountId, Long categoryId, Character type, LocalDate from, LocalDate to,
                                      Pageable pageable) {
        return service.findAll(owner.getId(), accountId, categoryId, type, from, to, pageable);
    }

    private List<Long> ids(Page<Transaction> page) {
        return page.getContent().stream().map(Transaction::getId).toList();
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

    private FinancialAccount persistAccount(AccessAccount accountOwner, FinancialAccountType type, String name) {
        return entityManager.persist(FinancialAccount.builder()
                .accessAccount(accountOwner)
                .financialAccountType(type)
                .name(name)
                .initialBalance(BigDecimal.ZERO)
                .status('A')
                .build());
    }

    private Transaction persistTransaction(FinancialAccount account, Category category, LocalDate date,
                                           String amount) {
        return entityManager.persist(Transaction.builder()
                .financialAccount(account)
                .category(category)
                .amount(new BigDecimal(amount))
                .date(date)
                .build());
    }
}
