package com.icesi.repository;

import com.icesi.model.FinancialAccountType;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@DisplayName("Consultas de tipos de cuenta")
class FinancialAccountTypeRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private IFinancialAccountTypeRepository typeRepository;

    @Test
    @DisplayName("RN-04: el nombre repetido se detecta sin distinguir mayúsculas")
    void existsByNameIgnoresCase() {
        entityManager.persistAndFlush(FinancialAccountType.builder().name("Efectivo prueba").build());

        assertTrue(typeRepository.existsByNameIgnoreCase("efectivo PRUEBA"));
        assertTrue(typeRepository.existsByNameIgnoreCase("Efectivo prueba"));
        assertFalse(typeRepository.existsByNameIgnoreCase("Otro tipo"));
    }

    @Test
    @DisplayName("RN-04: con IdNot se excluye el propio registro (update con su mismo nombre)")
    void existsByNameExcludesOwnRecord() {
        FinancialAccountType own = entityManager.persistAndFlush(
                FinancialAccountType.builder().name("Tipo propio").build());
        FinancialAccountType other = entityManager.persistAndFlush(
                FinancialAccountType.builder().name("Tipo ajeno").build());

        assertFalse(typeRepository.existsByNameIgnoreCaseAndIdNot("tipo propio", own.getId()));
        assertTrue(typeRepository.existsByNameIgnoreCaseAndIdNot("tipo propio", other.getId()));
    }
}
