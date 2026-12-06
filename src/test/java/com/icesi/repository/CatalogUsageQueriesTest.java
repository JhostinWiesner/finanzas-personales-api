package com.icesi.repository;

import com.icesi.model.AccessAccount;
import com.icesi.model.Currency;
import com.icesi.model.UserSettings;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@DisplayName("Consulta de uso del catálogo de monedas")
class CatalogUsageQueriesTest {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private IUserSettingsRepository userSettingsRepository;

    private Currency usedCurrency;
    private Currency freeCurrency;

    @BeforeEach
    void setUp() {
        usedCurrency = entityManager.persist(Currency.builder().code("QQA").name("Moneda usada").symbol("Q").build());
        freeCurrency = entityManager.persist(Currency.builder().code("QQB").name("Moneda libre").symbol("Q").build());
        AccessAccount account = entityManager.persist(AccessAccount.builder()
                .email("catalogos.uso@icesi.edu.co").passwordHash("hash").fullName("Usuario de prueba")
                .status('A').registrationDate(LocalDate.of(2026, 1, 1)).build());
        // El id sale de la cuenta por @MapsId: no se asigna a mano.
        entityManager.persist(UserSettings.builder().accessAccount(account).currency(usedCurrency).build());
        entityManager.flush();
    }

    @Test
    @DisplayName("CA-20 / RN-09: existsByCurrencyCode es verdadero con una fila de user_settings y falso sin ella")
    void currencyUsage() {
        assertTrue(userSettingsRepository.existsByCurrencyCode(usedCurrency.getCode()));
        assertFalse(userSettingsRepository.existsByCurrencyCode(freeCurrency.getCode()));
    }
}
