package com.icesi.repository;

import com.icesi.model.AcademicProgram;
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
@DisplayName("Consultas de uso y nombre de los catálogos de moneda y programa académico")
class CatalogUsageQueriesTest {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private IUserSettingsRepository userSettingsRepository;
    @Autowired
    private IAcademicProgramRepository academicProgramRepository;

    private Currency usedCurrency;
    private Currency freeCurrency;
    private AcademicProgram usedProgram;
    private AcademicProgram freeProgram;

    @BeforeEach
    void setUp() {
        usedCurrency = entityManager.persist(Currency.builder().code("QQA").name("Moneda usada").symbol("Q").build());
        freeCurrency = entityManager.persist(Currency.builder().code("QQB").name("Moneda libre").symbol("Q").build());
        usedProgram = entityManager.persist(AcademicProgram.builder().name("Programa Usado de Prueba").build());
        freeProgram = entityManager.persist(AcademicProgram.builder().name("Programa Libre de Prueba").build());
        AccessAccount account = entityManager.persist(AccessAccount.builder()
                .email("catalogos.uso@icesi.edu.co").passwordHash("hash").fullName("Usuario de prueba")
                .status('A').registrationDate(LocalDate.of(2026, 1, 1)).build());
        // El id sale de la cuenta por @MapsId: no se asigna a mano.
        entityManager.persist(UserSettings.builder().accessAccount(account)
                .academicProgram(usedProgram).currency(usedCurrency).build());
        entityManager.flush();
    }

    @Test
    @DisplayName("CA-20 / RN-09: existsByCurrencyCode es verdadero con una fila de user_settings y falso sin ella")
    void currencyUsage() {
        assertTrue(userSettingsRepository.existsByCurrencyCode(usedCurrency.getCode()));
        assertFalse(userSettingsRepository.existsByCurrencyCode(freeCurrency.getCode()));
    }

    @Test
    @DisplayName("CA-35 / RN-12: existsByAcademicProgramId es verdadero con un usuario asignado y falso sin él")
    void academicProgramUsage() {
        assertTrue(userSettingsRepository.existsByAcademicProgramId(usedProgram.getId()));
        assertFalse(userSettingsRepository.existsByAcademicProgramId(freeProgram.getId()));
    }

    @Test
    @DisplayName("CA-28 / RN-11: existsByNameIgnoreCase ignora mayúsculas y minúsculas")
    void nameExistsIgnoringCase() {
        assertTrue(academicProgramRepository.existsByNameIgnoreCase("programa libre de prueba"));
        assertTrue(academicProgramRepository.existsByNameIgnoreCase("PROGRAMA LIBRE DE PRUEBA"));
        assertFalse(academicProgramRepository.existsByNameIgnoreCase("Programa que no existe"));
    }

    @Test
    @DisplayName("CA-31 / CA-32: existsByNameIgnoreCaseAndIdNot excluye el propio programa pero detecta el de otro")
    void nameExistsExcludingSelf() {
        assertFalse(academicProgramRepository
                .existsByNameIgnoreCaseAndIdNot("PROGRAMA LIBRE DE PRUEBA", freeProgram.getId()));
        assertTrue(academicProgramRepository
                .existsByNameIgnoreCaseAndIdNot("PROGRAMA LIBRE DE PRUEBA", usedProgram.getId()));
    }
}
